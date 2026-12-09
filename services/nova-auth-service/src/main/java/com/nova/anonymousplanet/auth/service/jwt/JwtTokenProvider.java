package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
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
import java.time.Duration;
import java.util.Date;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.infrastructure.jwt
 * fileName : JwtTokenProvider
 * author : Jinhong Min
 * date : 2025-04-21
 * description : JWT 토큰(Access/Refresh)의 생성, 검증 및 클레임 추출 기능을 담당하는 유틸리티 클래스.
 *               인증 서버에서 JWT 기반 인증 로직 구현 시 핵심적인 역할을 하며, 보안 키를 기반으로 서명된 토큰을 발급하고
 *               클라이언트로부터 전달받은 토큰의 유효성을 확인하고 필요한 정보를 추출하는 역할을 수행함.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-21         Jinhong Min         최초 생성
 * 2026-12-08      Jinhong Min      refresh 토큰 서명 키를 refresh 키로 수정, 파싱 실패 로그에서 토큰 원문 제거
 * 2026-12-09      Jinhong Min      만료 시간을 Duration으로 변경 (밀리초 설정값을 초로 보고 1000배 길어지던 문제 수정)
 * ==============================================
 */
@Slf4j
@Component
public class JwtTokenProvider {
    // 설정값이 숫자만 있으면 밀리초로 해석된다. (예: 900000 = 15분, "15m"/"14d" 형식도 가능)
    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;
    private final SecretKey accessSecretKey;
    private final SecretKey refreshSecretKey;

    public JwtTokenProvider(
            @Value("${nova.auth.jwt.access-token.secret}") String accessSecretKey,
            @Value("${nova.auth.jwt.refresh-token.secret}") String refreshSecretKey,
            @Value("${nova.auth.jwt.access-token.expiration}") Duration accessTokenExpiration,
            @Value("${nova.auth.jwt.refresh-token.expiration}") Duration refreshTokenExpiration
    ) {
        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
        this.accessSecretKey = Keys.hmacShaKeyFor(accessSecretKey.getBytes(StandardCharsets.UTF_8));
        this.refreshSecretKey = Keys.hmacShaKeyFor(refreshSecretKey.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Access Token을 생성합니다.
     * userUuid와 Role, deviceId를 저장
     */
    public String createAccessToken(TokenDto.IssueRequest reqDto) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpiration.toMillis());

        return Jwts.builder()
                .subject(reqDto.userUuid())
                .issuedAt(now)
                .expiration(expiry)
                .claim("role", reqDto.role().getCode())
                .claim("deviceId", reqDto.deviceId())
                .signWith(accessSecretKey, Jwts.SIG.HS256)
                .compact()
                ;
    }

    /**
     * Refresh Token을 생성합니다.
     * userUuid와 deviceId를 저장
     */
    public String createRefreshToken(TokenDto.IssueRequest reqDto) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + refreshTokenExpiration.toMillis());

        return Jwts.builder()
                .subject(reqDto.userUuid())
                .issuedAt(now)
                .expiration(expiry)
                .claim("deviceId", reqDto.deviceId())
                .signWith(refreshSecretKey, Jwts.SIG.HS256) // 검증(validateRefreshToken)과 같은 refresh 키로 서명
                .compact();
    }

    /**
     * AccessToken의 유효성을 검증합니다.
     */
    public boolean validateAccessToken(String token) {
        return validateToken(token, accessSecretKey);
    }

    /**
     * RefreshToken의 유효성을 검증합니다.
     */
    public boolean validateRefreshToken(String token) {
        return validateToken(token, refreshSecretKey);
    }

    /**
     * JWT 토큰의 서명과 만료 여부를 검증합니다.
     * @param token
     * @param key
     * @return
     */
    private boolean validateToken(String token, SecretKey key) {
       try {
           Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
           return true;
       } catch (io.jsonwebtoken.security.SecurityException | MalformedJwtException e) {
           log.error("code: C001-001, message: 잘못된 JWT 서명입니다.");
       } catch (ExpiredJwtException e) {
           log.error("code: C001-002, message: 만료된 JWT 토큰입니다.");
       } catch (UnsupportedJwtException e) {
           log.error("code: C001-003, message: 지원되지 않는 JWT 토큰입니다.");
       } catch (IllegalArgumentException e) {
           log.error("code: C001-004, message: JWT 토큰이 잘못되었습니다.");
       }
       return false;
    }

    /**
     * Access Token에서 Claims 정보를 추출합니다.
     */
    public Claims getAccessTokenClaims(String token) {
        return parseClaims(token, accessSecretKey, "accessToken");
    }

    /**
     * Refresh Token에서 Claims 정보를 추출합니다.
     */
    public Claims getRefreshTokenClaims(String token) {
        return parseClaims(token, refreshSecretKey, "refreshToken");
    }

    /**
     * JWT 토큰에서 Claims를 파싱하여 반환합니다.
     */
    private Claims parseClaims(String token, SecretKey key, String tokenType) {
        try {
            return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            log.error("{} 클레임 파싱 실패: {}", tokenType, e.getMessage()); // 토큰 원문은 로그에 남기지 않는다
            throw new RuntimeException(tokenType + " 파싱 실패", e);
        }
    }
}
