package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.exception.NovaGatewayAuthException;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.gateway.service.jwt.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JwtAuthenticationManager: access 토큰 검증 + Redis 세션 확인
 */
class JwtAuthenticationManagerTest {

    private static final String TOKEN = "access-token";
    private static final String UUID = "user-uuid";
    private static final String DEVICE_ID = "device-1";

    private JwtTokenProvider tokenProvider;
    private JwtRefreshTokenStore store;
    private JwtAuthenticationManager manager;

    @BeforeEach
    void setUp() {
        tokenProvider = mock(JwtTokenProvider.class);
        store = mock(JwtRefreshTokenStore.class);
        manager = new JwtAuthenticationManager(tokenProvider, store);

        when(tokenProvider.validateAccessToken(TOKEN)).thenReturn(null);
        when(tokenProvider.getUserUuid(TOKEN)).thenReturn(UUID);
        when(tokenProvider.getRole(TOKEN)).thenReturn("USER");
        when(tokenProvider.getDeviceId(TOKEN)).thenReturn(DEVICE_ID);
    }

    private Authentication request() {
        return new UsernamePasswordAuthenticationToken(null, TOKEN);
    }

    private GatewayErrorCode errorCodeOf(Runnable call) {
        NovaGatewayAuthException e = assertThrows(NovaGatewayAuthException.class, call::run);
        return (GatewayErrorCode) e.getErrorCode();
    }

    @Test
    @DisplayName("세션이 있으면 Redis의 userId·상태와 토큰의 uuid·role·deviceId로 인증 정보를 만든다")
    void authenticatesWithSession() {
        when(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)))
                .thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(42L, "ACTIVE")));

        Authentication result = manager.authenticate(request()).block();

        assertEquals(new UserPrincipal(42L, UUID, "USER", "ACTIVE", DEVICE_ID), result.getPrincipal());
        assertEquals("ROLE_USER", result.getAuthorities().iterator().next().getAuthority());
        // 세션 확인과 정보 조회를 Redis 1회 조회로 처리한다
        verify(store, times(1)).get(any());
    }

    @Test
    @DisplayName("세션이 지워졌으면(로그아웃·정지 등) TOKEN_INVALID로 거부한다")
    void rejectsWhenSessionDeleted() {
        when(store.get(any())).thenReturn(Optional.empty());

        assertEquals(GatewayErrorCode.TOKEN_INVALID, errorCodeOf(() -> manager.authenticate(request()).block()));
    }

    @Test
    @DisplayName("토큰 검증에 실패하면 그 에러 코드로 거부하고 Redis는 조회하지 않는다")
    void rejectsInvalidTokenWithoutRedis() {
        when(tokenProvider.validateAccessToken(TOKEN)).thenReturn(Map.of(
                "code", GatewayErrorCode.TOKEN_EXPIRED.getCode(),
                "message", "토큰이 만료 되었습니다."));

        assertEquals(GatewayErrorCode.TOKEN_EXPIRED, errorCodeOf(() -> manager.authenticate(request()).block()));
        verify(store, never()).get(any());
    }

    @Test
    @DisplayName("Redis 연동에 실패하면 UNAUTHORIZED로 거부한다")
    void rejectsWhenRedisFails() {
        when(store.get(any())).thenThrow(new IllegalStateException("redis down"));

        assertEquals(GatewayErrorCode.UNAUTHORIZED, errorCodeOf(() -> manager.authenticate(request()).block()));
    }

    @Test
    @DisplayName("토큰의 권한 값이 실제 형식(ROLE_ADMIN)이면 ROLE_ 을 다시 붙이지 않는다")
    void authorityFromRealTokenFormat() {
        when(tokenProvider.getRole(TOKEN)).thenReturn("ROLE_ADMIN");
        when(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)))
                .thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(42L, "NORMAL")));

        Authentication result = manager.authenticate(request()).block();

        assertEquals("ROLE_ADMIN", result.getAuthorities().iterator().next().getAuthority());
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "\"{0}\" → {1}")
    @org.junit.jupiter.params.provider.CsvSource({"ROLE_USER, ROLE_USER", "ROLE_MANAGER, ROLE_MANAGER", "ADMIN, ROLE_ADMIN", "'', ROLE_USER"})
    @DisplayName("권한 이름 변환: ROLE_ 은 한 번만 붙고, 값이 없으면 ROLE_USER")
    void toAuthority(String role, String expected) {
        assertEquals(expected, JwtAuthenticationManager.toAuthority(role));
    }
}
