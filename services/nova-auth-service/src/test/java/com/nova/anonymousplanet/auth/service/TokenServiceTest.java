package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.token.TokenException;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.auth.service.jwt.JwtTokenProvider;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TokenService 단위 테스트
 * 재발급은 DB를 보지 않고 Redis 세션만으로 동작하며, 세션이 없거나 불일치하면 401(TOKEN_INVALID)로 거절한다.
 */
@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    private static final String USER_UUID = "user-uuid-1";
    private static final String DEVICE_ID = "device-1";
    private static final String OLD_REFRESH_TOKEN = "old-refresh-token";
    // 설정과 같은 값: access 15분, refresh 14일 → 응답·Redis TTL은 초 단위
    private static final Duration ACCESS_EXPIRATION = Duration.ofMinutes(15);
    private static final Duration REFRESH_EXPIRATION = Duration.ofDays(14);
    private static final long ACCESS_EXPIRE = 900L;
    private static final long REFRESH_EXPIRE = 1_209_600L;
    private static final int MAX_DEVICE = 3;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private JwtRefreshTokenStore tokenStore;

    @Mock
    private AccessRecorder accessRecorder;

    @InjectMocks
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tokenService, "accessTokenExpiration", ACCESS_EXPIRATION);
        ReflectionTestUtils.setField(tokenService, "refreshTokenExpiration", REFRESH_EXPIRATION);
        ReflectionTestUtils.setField(tokenService, "maxDevice", MAX_DEVICE);
    }

    private static RefreshTokenStoreDto.GetResponse session(String deviceId, Long issuedAt) {
        return new RefreshTokenStoreDto.GetResponse(
                USER_UUID, deviceId, 10L, "token-" + deviceId, UserRoleCode.USER, UserStatusCode.NORMAL, issuedAt);
    }

    private static TokenDto.IssueRequest issueRequest(String deviceId) {
        return new TokenDto.IssueRequest(10L, USER_UUID, deviceId, UserRoleCode.USER, UserStatusCode.NORMAL);
    }

    private static TokenDto.ReIssueRequest reIssueRequest() {
        return new TokenDto.ReIssueRequest(OLD_REFRESH_TOKEN);
    }

    /** refresh 토큰 서명 검증 통과 + 토큰 안의 uuid·deviceId */
    private void givenValidRefreshToken(String userUuid, String deviceId) {
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn(userUuid);
        when(jwt.getClaimAsString("deviceId")).thenReturn(deviceId);
        when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(true);
        when(tokenProvider.getRefreshTokenClaims(OLD_REFRESH_TOKEN)).thenReturn(jwt);
    }

    private static void assertTokenInvalid(TokenException e) {
        assertEquals(AuthErrorCode.TOKEN_INVALID, e.getErrorCode());
    }

    @Nested
    @DisplayName("Issue (로그인 발급 - 최대 기기 수 제한)")
    class IssueWithDeviceLimit {

        @BeforeEach
        void stubTokens() {
            lenient().when(tokenProvider.createAccessToken(any())).thenReturn("access");
            lenient().when(tokenProvider.createRefreshToken(any())).thenReturn("refresh");
        }

        @Test
        @DisplayName("최대 기기 수 미만이면 세션을 삭제하지 않고 발급한다")
        void underLimit() {
            when(tokenStore.getAll(any())).thenReturn(List.of(session("a", 1L), session("b", 2L)));

            tokenService.Issue(issueRequest("new"));

            verify(tokenStore, never()).delete(any());
            verify(tokenStore).store(any());
        }

        @Test
        @DisplayName("최대 기기 수에 도달한 상태에서 새 기기로 로그인하면 마지막 발급 시각이 가장 오래된 세션 1개를 삭제한다")
        void evictsOldest() {
            when(tokenStore.getAll(any())).thenReturn(List.of(session("a", 300L), session("b", 100L), session("c", 200L)));

            tokenService.Issue(issueRequest("new"));

            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, "b"));
            verify(tokenStore, times(1)).delete(any());
            verify(tokenStore).store(any());
        }

        @Test
        @DisplayName("이미 로그인된 기기로 다시 로그인하면 기기 수가 늘지 않으므로 삭제하지 않는다")
        void sameDeviceRelogin() {
            when(tokenStore.getAll(any())).thenReturn(List.of(session("a", 1L), session("b", 2L), session("c", 3L)));

            tokenService.Issue(issueRequest("b"));

            verify(tokenStore, never()).delete(any());
        }

        @Test
        @DisplayName("설정이 줄어 이미 초과 상태면 새 기기 자리가 생길 때까지 오래된 순으로 삭제한다 (발급 시각 없는 이전 형식이 가장 오래된 것)")
        void evictsMultipleWhenOverLimit() {
            when(tokenStore.getAll(any())).thenReturn(List.of(
                    session("a", 400L), session("legacy", null), session("b", 100L), session("c", 300L), session("d", 200L)));

            tokenService.Issue(issueRequest("new"));

            // 5개 → 새 기기 포함 3개가 되도록 3개 삭제: legacy(null), b(100), d(200)
            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, "legacy"));
            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, "b"));
            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, "d"));
            verify(tokenStore, times(3)).delete(any());
        }
    }

    @Nested
    @DisplayName("reIssue (토큰 재발급)")
    class ReIssue {

        @Test
        @DisplayName("refresh 토큰 서명·만료 검증에 실패하면 401이고 Redis를 조회하지 않는다")
        void invalidSignature() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(false);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenStore, never()).validate(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("토큰에 uuid나 deviceId가 없으면 401이고 Redis를 조회하지 않는다")
        void missingClaims() {
            givenValidRefreshToken(USER_UUID, null);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenStore, never()).validate(any());
        }

        @Test
        @DisplayName("Redis 비교는 요청 값이 아닌 토큰 안의 uuid·deviceId와 요청 refresh 토큰으로 한다")
        void validatesWithTokenClaims() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(any())).thenReturn(false);

            assertThrows(TokenException.class, () -> tokenService.reIssue(reIssueRequest()));

            verify(tokenStore).validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, OLD_REFRESH_TOKEN));
        }

        @Test
        @DisplayName("Redis에 저장된 토큰과 다르면 401이고 새 토큰을 만들지 않는다")
        void storeMismatch() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(any())).thenReturn(false);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenProvider, never()).createAccessToken(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("검증 직후 세션이 삭제되어 조회 결과가 없으면 500이 아니라 401이다")
        void sessionDeletedAfterValidate() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(any())).thenReturn(true);
            when(tokenStore.get(any())).thenReturn(Optional.empty());

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenProvider, never()).createAccessToken(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("정상이면 Redis 세션의 userId·권한·상태로 새 토큰을 만들고 새 refresh 토큰을 저장한다 (유효 시간은 초 단위)")
        void success() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(any())).thenReturn(true);
            when(tokenStore.get(any())).thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(
                    USER_UUID, DEVICE_ID, 10L, OLD_REFRESH_TOKEN, UserRoleCode.USER, UserStatusCode.NORMAL, 1L)));
            when(tokenProvider.createAccessToken(any())).thenReturn("new-access-token");
            when(tokenProvider.createRefreshToken(any())).thenReturn("new-refresh-token");

            TokenDto.ReIssueResponse response = tokenService.reIssue(reIssueRequest());

            // 새 토큰의 주인 정보는 Redis 세션 값 그대로
            ArgumentCaptor<TokenDto.IssueRequest> issueCaptor = ArgumentCaptor.forClass(TokenDto.IssueRequest.class);
            verify(tokenProvider).createAccessToken(issueCaptor.capture());
            assertEquals(new TokenDto.IssueRequest(10L, USER_UUID, DEVICE_ID, UserRoleCode.USER, UserStatusCode.NORMAL),
                    issueCaptor.getValue());

            // 새 refresh 토큰으로 Redis 세션 교체
            ArgumentCaptor<RefreshTokenStoreDto.StoreRequest> storeCaptor = ArgumentCaptor.forClass(RefreshTokenStoreDto.StoreRequest.class);
            verify(tokenStore).store(storeCaptor.capture());
            assertEquals("new-refresh-token", storeCaptor.getValue().refreshToken());
            assertEquals(DEVICE_ID, storeCaptor.getValue().deviceId());
            assertEquals(REFRESH_EXPIRE, storeCaptor.getValue().expirationSeconds());

            TokenDto.IssueResponse tokenInfo = response.tokenInfo();
            assertEquals("new-access-token", tokenInfo.accessToken());
            assertEquals("Bearer", tokenInfo.tokenType());
            assertEquals(ACCESS_EXPIRE, tokenInfo.expiresIn());
            assertEquals("new-refresh-token", tokenInfo.refreshToken());
            assertEquals(REFRESH_EXPIRE, tokenInfo.refreshTokenExpiresIn());
        }
    }

    @Nested
    @DisplayName("logout / logoutAll (로그아웃)")
    class Logout {

        private TokenDto.LogoutRequest logoutRequest() {
            return new TokenDto.LogoutRequest(OLD_REFRESH_TOKEN);
        }

        @Test
        @DisplayName("현재 기기 로그아웃: refresh 토큰이 유효하면 토큰 안의 uuid·deviceId 세션만 삭제한다")
        void logoutSuccess() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, OLD_REFRESH_TOKEN))).thenReturn(true);

            tokenService.logout(logoutRequest());

            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, DEVICE_ID));
            verify(tokenStore, never()).deleteAll(any());
        }

        @Test
        @DisplayName("현재 기기 로그아웃: refresh 토큰 서명·만료 검증에 실패하면 401이고 삭제하지 않는다")
        void logoutInvalidSignature() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(false);

            TokenException e = assertThrows(TokenException.class, () -> tokenService.logout(logoutRequest()));

            assertTokenInvalid(e);
            verify(tokenStore, never()).delete(any());
        }

        @Test
        @DisplayName("현재 기기 로그아웃: Redis 저장 토큰과 다르면(이미 재발급·로그아웃됨) 401이고 삭제하지 않는다")
        void logoutStoreMismatch() {
            givenValidRefreshToken(USER_UUID, DEVICE_ID);
            when(tokenStore.validate(any())).thenReturn(false);

            TokenException e = assertThrows(TokenException.class, () -> tokenService.logout(logoutRequest()));

            assertTokenInvalid(e);
            verify(tokenStore, never()).delete(any());
        }

        @Test
        @DisplayName("전체 로그아웃: 인증된 회원 uuid의 모든 기기 세션을 삭제한다")
        void logoutAllSuccess() {
            tokenService.logoutAll(USER_UUID);

            ArgumentCaptor<RefreshTokenStoreDto.DeleteRequest> captor = ArgumentCaptor.forClass(RefreshTokenStoreDto.DeleteRequest.class);
            verify(tokenStore).deleteAll(captor.capture());
            assertEquals(USER_UUID, captor.getValue().userUuid());
            assertNull(captor.getValue().deviceId());
        }

        @Test
        @DisplayName("전체 로그아웃: 인증된 회원 정보가 없으면 401(UNAUTHORIZED)이고 삭제하지 않는다")
        void logoutAllWithoutAuthentication() {
            UnauthorizedException nullUuid = assertThrows(UnauthorizedException.class, () -> tokenService.logoutAll(null));
            assertThrows(UnauthorizedException.class, () -> tokenService.logoutAll(" "));

            assertEquals(CommonErrorCode.UNAUTHORIZED, nullUuid.getErrorCode());
            verify(tokenStore, never()).deleteAll(any());
        }
    }
}
