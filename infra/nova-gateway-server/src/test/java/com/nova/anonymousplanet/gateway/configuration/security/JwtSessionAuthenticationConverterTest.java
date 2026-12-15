package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.exception.NovaGatewayAuthException;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JwtSessionAuthenticationConverter: 검증된 토큰 + Redis 세션 → 인증 정보
 */
class JwtSessionAuthenticationConverterTest {

    private static final String UUID = "user-uuid";
    private static final String DEVICE_ID = "device-1";

    private final JwtRefreshTokenStore store = mock(JwtRefreshTokenStore.class);
    private final JwtSessionAuthenticationConverter converter = new JwtSessionAuthenticationConverter(store);

    private static Jwt jwt(String role) {
        return Jwt.withTokenValue("token").header("alg", "HS256")
                .subject(UUID).claim("role", role).claim("deviceId", DEVICE_ID).build();
    }

    private GatewayErrorCode errorCode() {
        NovaGatewayAuthException e = assertThrows(NovaGatewayAuthException.class,
                () -> converter.convert(jwt("ROLE_USER")).block());
        return (GatewayErrorCode) e.getErrorCode();
    }

    @Test
    @DisplayName("세션이 있으면 Redis의 userId·상태와 토큰의 uuid·role·deviceId로 인증 정보를 만든다")
    void authenticatesWithSession() {
        when(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)))
                .thenReturn(Optional.of(new RefreshTokenStoreDto.GetResponse(42L, "NORMAL")));

        Authentication result = converter.convert(jwt("ROLE_ADMIN")).block();

        assertEquals(new UserPrincipal(42L, UUID, "ROLE_ADMIN", "NORMAL", DEVICE_ID), result.getPrincipal());
        assertEquals("ROLE_ADMIN", result.getAuthorities().iterator().next().getAuthority());
        // 세션 확인과 정보 조회를 Redis 1회 조회로 처리한다
        verify(store, times(1)).get(any());
    }

    @Test
    @DisplayName("세션이 지워졌으면(로그아웃·정지 등) TOKEN_INVALID로 거부한다")
    void rejectsWhenSessionDeleted() {
        when(store.get(any())).thenReturn(Optional.empty());

        assertEquals(GatewayErrorCode.TOKEN_INVALID, errorCode());
    }

    @Test
    @DisplayName("Redis 연동에 실패하면 UNAUTHORIZED로 거부한다")
    void rejectsWhenRedisFails() {
        when(store.get(any())).thenThrow(new IllegalStateException("redis down"));

        assertEquals(GatewayErrorCode.UNAUTHORIZED, errorCode());
    }

    @ParameterizedTest(name = "\"{0}\" → {1}")
    @CsvSource({"ROLE_USER, ROLE_USER", "ROLE_MANAGER, ROLE_MANAGER", "ADMIN, ROLE_ADMIN", "'', ROLE_USER"})
    @DisplayName("권한 이름 변환: ROLE_ 은 한 번만 붙고, 값이 없으면 ROLE_USER")
    void toAuthority(String role, String expected) {
        assertEquals(expected, JwtSessionAuthenticationConverter.toAuthority(role));
    }
}
