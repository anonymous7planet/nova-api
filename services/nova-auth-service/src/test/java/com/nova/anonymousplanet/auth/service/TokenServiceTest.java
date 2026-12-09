package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.token.TokenException;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.auth.service.jwt.JwtTokenProvider;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private JwtRefreshTokenStore tokenStore;

    @InjectMocks
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(tokenService, "accessTokenExpiration", ACCESS_EXPIRATION);
        ReflectionTestUtils.setField(tokenService, "refreshTokenExpiration", REFRESH_EXPIRATION);
    }

    private static TokenDto.ReIssueRequest reIssueRequest() {
        return new TokenDto.ReIssueRequest(USER_UUID, DEVICE_ID);
    }

    private static void assertTokenInvalid(TokenException e) {
        assertEquals(AuthErrorCode.TOKEN_INVALID, e.getErrorCode());
    }

    @Nested
    @DisplayName("reIssue (토큰 재발급)")
    class ReIssue {

        @Test
        @DisplayName("refresh 토큰 서명·만료 검증에 실패하면 401이고 Redis를 조회하지 않는다")
        void invalidSignature() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(false);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(OLD_REFRESH_TOKEN, reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenStore, never()).validate(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("Redis에 저장된 토큰과 다르면 401이고 새 토큰을 만들지 않는다")
        void storeMismatch() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(true);
            when(tokenStore.validate(any())).thenReturn(false);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(OLD_REFRESH_TOKEN, reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenProvider, never()).createAccessToken(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("검증 직후 세션이 삭제되어 조회 결과가 없으면 500이 아니라 401이다")
        void sessionDeletedAfterValidate() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(true);
            when(tokenStore.validate(any())).thenReturn(true);
            when(tokenStore.get(any())).thenReturn(Optional.empty());

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.reIssue(OLD_REFRESH_TOKEN, reIssueRequest()));

            assertTokenInvalid(e);
            verify(tokenProvider, never()).createAccessToken(any());
            verify(tokenStore, never()).store(any());
        }

        @Test
        @DisplayName("정상이면 Redis 세션의 userId·권한·상태로 새 토큰을 만들고 새 refresh 토큰을 저장한다 (유효 시간은 초 단위)")
        void success() {
            when(tokenProvider.validateRefreshToken(OLD_REFRESH_TOKEN)).thenReturn(true);
            when(tokenStore.validate(any())).thenReturn(true);
            when(tokenStore.get(any())).thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(
                    USER_UUID, DEVICE_ID, 10L, OLD_REFRESH_TOKEN, UserRoleCode.USER, UserStatusCode.NORMAL)));
            when(tokenProvider.createAccessToken(any())).thenReturn("new-access-token");
            when(tokenProvider.createRefreshToken(any())).thenReturn("new-refresh-token");

            TokenDto.ReIssueResponse response = tokenService.reIssue(OLD_REFRESH_TOKEN, reIssueRequest());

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
    @DisplayName("deleteToken / deleteAllToken (세션 삭제)")
    class Delete {

        @Test
        @DisplayName("기기 세션 삭제 시 refresh 토큰이 Redis 값과 다르면 401이고 삭제하지 않는다")
        void deleteTokenMismatch() {
            when(tokenStore.validate(any())).thenReturn(false);

            TokenException e = assertThrows(TokenException.class,
                    () -> tokenService.deleteToken(DEVICE_ID, new TokenDto.DeleteRequest(USER_UUID, OLD_REFRESH_TOKEN)));

            assertTokenInvalid(e);
            verify(tokenStore, never()).delete(any());
        }

        @Test
        @DisplayName("기기 세션 삭제 시 검증에 성공하면 해당 기기 세션만 삭제한다")
        void deleteTokenSuccess() {
            when(tokenStore.validate(any())).thenReturn(true);

            tokenService.deleteToken(DEVICE_ID, new TokenDto.DeleteRequest(USER_UUID, OLD_REFRESH_TOKEN));

            verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, DEVICE_ID));
        }

        @Test
        @DisplayName("전체 세션 삭제는 회원의 모든 기기 세션을 삭제한다 (상태·권한 변경 시 사용)")
        void deleteAllToken() {
            tokenService.deleteAllToken(new TokenDto.DeleteRequest(USER_UUID, null));

            ArgumentCaptor<RefreshTokenStoreDto.DeleteRequest> captor = ArgumentCaptor.forClass(RefreshTokenStoreDto.DeleteRequest.class);
            verify(tokenStore).deleteAll(captor.capture());
            assertEquals(USER_UUID, captor.getValue().userUuid());
            assertNull(captor.getValue().deviceId());
        }
    }
}
