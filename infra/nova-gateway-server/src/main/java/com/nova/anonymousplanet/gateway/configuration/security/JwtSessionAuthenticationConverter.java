package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.exception.NovaGatewayAuthException;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : JwtSessionAuthenticationConverter
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 검증이 끝난 토큰(Jwt) + Redis 세션 → 인증 정보(UserPrincipal).
 *               서명·만료는 Spring Security(ReactiveJwtDecoder)가 먼저 확인하고, 여기서는 로그인 세션이 남아 있는지만 본다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성 (JwtAuthenticationManager 의 세션 확인 부분을 옮김)
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtSessionAuthenticationConverter implements Converter<Jwt, Mono<AbstractAuthenticationToken>> {

    private final JwtRefreshTokenStore jwtRefreshTokenStore;

    @Override
    public Mono<AbstractAuthenticationToken> convert(Jwt jwt) {
        String uuid = jwt.getSubject();
        String role = jwt.getClaimAsString("role");
        String deviceId = jwt.getClaimAsString("deviceId");

        // RedisTemplate은 블로킹 방식이므로 이벤트 루프가 아닌 별도 스레드에서 실행한다.
        return Mono.fromCallable(() -> jwtRefreshTokenStore.get(new RefreshTokenStoreDto.GetRequest(uuid, deviceId)))
                .subscribeOn(Schedulers.boundedElastic())
                // 세션 없음 = 로그아웃·정지·권한 변경 등으로 세션이 지워진 상태
                .map(session -> session.orElseThrow(
                        () -> new NovaGatewayAuthException(GatewayErrorCode.TOKEN_INVALID, "리프레시 토큰 세션 없음")))
                .<AbstractAuthenticationToken>map(session -> {
                    log.debug(">>>> [JwtSession] Redis 검증 완료 - User: {}, Status: {}", uuid, session.userStatus());
                    UserPrincipal principal = new UserPrincipal(session.userId(), uuid, role, session.userStatus(), deviceId);
                    return new UsernamePasswordAuthenticationToken(
                            principal, null, List.of(new SimpleGrantedAuthority(toAuthority(role))));
                })
                .onErrorMap(e -> !(e instanceof NovaGatewayAuthException), e -> {
                    log.error(">>>> [JwtSession] 인증 처리 중 오류", e);
                    return new NovaGatewayAuthException(GatewayErrorCode.UNAUTHORIZED);
                });
    }

    /**
     * 토큰의 권한 값 → Spring Security 권한 이름.
     * 토큰에는 이미 ROLE_USER 형식으로 들어 있으므로 ROLE_ 을 다시 붙이지 않는다 (ROLE_ROLE_USER 방지).
     */
    static String toAuthority(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_USER";
        }
        return role.startsWith("ROLE_") ? role : "ROLE_" + role;
    }
}
