package com.nova.anonymousplanet.gateway.service.jwt;

import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.service.jwt
 * fileName : JwtTokenProvider
 * description : access 토큰을 검증하고 클레임(uuid, role, deviceId)을 꺼낸다.
 *
 * gateway는 토큰을 만들지 않고 검증만 하므로 다음 설정은 필요 없다.
 * - 토큰 유효 시간: 만료 시각(exp)이 토큰 안에 들어 있어 검증할 때 자동으로 확인된다.
 * - refresh 토큰 시크릿: refresh 토큰은 auth 서비스(재발급)에서만 검증한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      사용하지 않는 유효 시간·refresh 시크릿 설정 제거
 * ==============================================
 */
@Slf4j
@Component
public class JwtTokenProvider {

    private final SecretKey accessSecretKey;

    public JwtTokenProvider(@Value("${nova.auth.jwt.access-token.secret}") String accessSecretKey) {
        this.accessSecretKey = Keys.hmacShaKeyFor(accessSecretKey.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * AccessToken의 유효성(서명·형식·만료)을 검증합니다.
     * @return 정상이면 null, 실패하면 code·message가 담긴 Map
     */
    public Map<String, String> validateAccessToken(String token) {
        Map<String, String> errorMap = new HashMap<>();
        try {
            Jwts.parser().verifyWith(accessSecretKey).build().parseSignedClaims(token);
            return null;
        } catch (io.jsonwebtoken.security.SecurityException | MalformedJwtException e) {
            log.error("잘못된 JWT 서명입니다.");
            errorMap.put("code", GatewayErrorCode.TOKEN_INVALID.getCode());
            errorMap.put("message", "잘못된 JWT 서명입니다.");
        } catch (ExpiredJwtException e) {
            log.error("만료된 JWT 토큰입니다.");
            errorMap.put("code", GatewayErrorCode.TOKEN_EXPIRED.getCode());
            errorMap.put("message", "토큰이 만료 되었습니다.");
        } catch (UnsupportedJwtException e) {
            log.error("지원되지 않는 JWT 토큰입니다.");
            errorMap.put("code", GatewayErrorCode.TOKEN_INVALID.getCode());
            errorMap.put("message", "지원되지 않는 JWT 토큰입니다.");
        } catch (IllegalArgumentException e) {
            log.error("JWT 토큰이 잘못되었습니다.");
            errorMap.put("code", GatewayErrorCode.TOKEN_INVALID.getCode());
            errorMap.put("message", "JWT 토큰이 잘못 되었습니다.");
        }
        return errorMap;
    }

    public String getUserUuid(String token){
        return Objects.requireNonNull(parseClaims(token)).getSubject();
    }

    public String getRole(String token) {
        return Objects.requireNonNull(parseClaims(token)).get("role", String.class);
    }

    public String getDeviceId(String token) {
        return Objects.requireNonNull(parseClaims(token)).get("deviceId", String.class);
    }

    /**
     * JWT 토큰에서 Claims를 파싱하여 반환합니다. 실패하면 null (토큰 값은 로그에 남기지 않는다)
     */
    private Claims parseClaims(String token) {
        try {
            return Jwts.parser()
                .verifyWith(accessSecretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            log.error("JWT 클레임 파싱 실패: {}", e.getClass().getSimpleName());
            return null;
        }
    }
}
