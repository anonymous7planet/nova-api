package com.nova.anonymousplanet.gateway.configuration.security;

import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.gateway.configuration.security.model.UserPrincipal;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import com.nova.anonymousplanet.gateway.exception.NovaGatewayAuthException;
import com.nova.anonymousplanet.gateway.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.gateway.service.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Collections;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration.security
 * fileName : JwtAuthenticationManager
 * author : Jinhong Min
 * date : 2026-03-10
 * description : access 토큰 검증 + Redis 세션 확인으로 인증 정보(UserPrincipal)를 만든다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-10      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      Redis 세션 조회를 1회로 통합, 블로킹 호출을 boundedElastic 스레드로 분리
 * 2026-12-12      Jinhong Min      권한 이름에 ROLE_ 이 두 번 붙던 문제 수정 (toAuthority)
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationManager implements ReactiveAuthenticationManager {

    private final JwtTokenProvider jwtTokenProvider;
    private final JwtRefreshTokenStore jwtRefreshTokenStore;

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {

        String authToken = authentication.getCredentials().toString();

        return Mono.just(authToken)
                .flatMap(token -> {
                    // 1. JwtTokenProvider를 통한 상세 검증
                    Map<String, String> errorMap = jwtTokenProvider.validateAccessToken(token);

                    // 2. 에러가 존재한다면 상세 메시지와 함께 예외 발생
                    if (errorMap != null && !errorMap.isEmpty()) {
                        log.error(">>>> [JwtAuthenticationManager] Validation Failed: {}", errorMap.get("message"));
                        ErrorCode errorCode = GatewayErrorCode.fromCode(errorMap.get("code"));
                        return Mono.error(new NovaGatewayAuthException(errorCode, errorMap.get("message")));
                    }
                    String uuid = jwtTokenProvider.getUserUuid(token);
                    String userRole = jwtTokenProvider.getRole(token);
                    String deviceId = jwtTokenProvider.getDeviceId(token);

                    // 3. Redis 세션 조회 (세션 확인 + userId·회원 상태 조회를 한 번에)
                    //    RedisTemplate은 블로킹 방식이므로 이벤트 루프가 아닌 별도 스레드에서 실행한다.
                    return Mono.fromCallable(() -> jwtRefreshTokenStore.get(new RefreshTokenStoreDto.GetRequest(uuid, deviceId)))
                            .subscribeOn(Schedulers.boundedElastic())
                            .flatMap(session -> session
                                    .map(Mono::just)
                                    // 세션 없음 = 로그아웃·정지·권한 변경 등으로 세션이 지워진 상태
                                    .orElseGet(() -> Mono.error(new NovaGatewayAuthException(GatewayErrorCode.TOKEN_INVALID, "리프레시 토큰 세션 없음"))))
                            .map(redisStore -> {
                                // 4. 모든 정보가 취합된 최종 UserPrincipal 생성
                                UserPrincipal principal = new UserPrincipal(
                                        redisStore.userId(),
                                        uuid,
                                        userRole,
                                        redisStore.userStatus(),
                                        deviceId
                                );

                                log.debug(">>>> [AuthManager] Redis 검증 완료 - User: {}, Status: {}", uuid, redisStore.userStatus());

                                return new UsernamePasswordAuthenticationToken(
                                        principal,
                                        null,
                                        Collections.singletonList(new SimpleGrantedAuthority(toAuthority(principal.role())))
                                );
                            })
                            .onErrorResume(e -> {
                                if (e instanceof NovaGatewayAuthException) return Mono.error(e);
                                log.error(">>>> [AuthManager] 인증 처리 중 오류", e);
                                return Mono.error(new NovaGatewayAuthException(GatewayErrorCode.UNAUTHORIZED));
                            });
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
