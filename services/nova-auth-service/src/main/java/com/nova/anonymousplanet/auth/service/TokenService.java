package com.nova.anonymousplanet.auth.service;



import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.exception.token.TokenException;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.auth.service.jwt.JwtTokenProvider;
import com.nova.anonymousplanet.core.exception.category.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : TokenService
 * author : Jinhong Min
 * date : 2025-05-16
 * description : 토큰 발급, 재발급, 제거 정의
 * - 앱은 로그인 응답의 accessToken·refreshToken을 저장하고, 재발급 시 refreshToken을 요청 본문으로 보낸다.
 * - deviceId는 앱이 생성해 보관하며, 계정당 로그인 기기 수를 제한하는 단위다.
 *
 * [최대 기기 수 제한] (nova.auth.jwt.max-device, 기본 5)
 * 새 기기로 로그인할 때 이미 최대 기기 수만큼 로그인되어 있으면, 마지막 발급(로그인·재발급) 시각이 가장 오래된 기기 세션을 삭제한다.
 * 삭제된 기기는 gateway 세션 확인에서 즉시 401이 되고, 재발급도 실패하므로 다시 로그인해야 한다.
 * 이미 로그인된 기기로 다시 로그인하면 기존 세션을 덮어쓰므로 기기 수가 늘지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-05-16      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      재발급 시 Redis 세션이 없으면 401 처리, 세션 무효화 규칙 문서화
 * 2026-12-09      Jinhong Min      만료 시간을 Duration으로 변경, Redis TTL과 응답 유효 시간을 초 단위로 수정
 * 2026-12-09      Jinhong Min      재발급 요청을 refresh 토큰 본문 방식으로 변경, 계정당 최대 로그인 기기 수 제한 추가
 * 2026-12-09      Jinhong Min      로그아웃 변경: 현재 기기는 refresh 토큰으로 본인 확인, 전체는 인증된 사용자 uuid만 사용
 * ==============================================
 *
 * [세션 무효화 규칙]
 * 재발급(reIssue)은 DB를 조회하지 않고 Redis 세션(userId, role, status)만 믿는다.
 * 따라서 회원의 상태(정지·탈퇴 등)나 권한이 바뀌면, 바꾸는 쪽에서 반드시 그 회원의 Redis 세션을 모두 삭제해야 한다.
 * - auth 서비스 안에서 변경: 변경 로직에서 JwtRefreshTokenStore.deleteAll(new DeleteRequest(userUuid, null)) 호출
 * - 다른 서비스에서 변경: Kafka 이벤트를 발행하고 auth 서비스가 수신해 삭제
 * 세션이 삭제되면 다음 재발급은 401이 되고, 재로그인 시 login()에서 DB 상태를 검사한다.
 * 이미 발급된 access 토큰은 만료될 때까지 유효하므로 access 토큰 유효 시간은 짧게 유지한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtTokenProvider tokenProvider;
    private final JwtRefreshTokenStore tokenStore;
    private final AccessRecorder accessRecorder;

    // 설정값이 숫자만 있으면 밀리초로 해석된다. (예: 900000 = 15분)
    @Value("${nova.auth.jwt.access-token.expiration}")
    private Duration accessTokenExpiration;

    @Value("${nova.auth.jwt.refresh-token.expiration}")
    private Duration refreshTokenExpiration;

    // 계정당 최대 로그인 기기 수
    @Value("${nova.auth.jwt.max-device:5}")
    private int maxDevice;


    /**
     * 로그인 시 토큰 발급
     * 새 기기이고 최대 기기 수에 도달했으면 가장 오래된 기기 세션을 먼저 삭제한다.
     */
    public TokenDto.IssueResponse Issue(TokenDto.IssueRequest request) {
        evictOldestSessionsIfFull(request.userUuid(), request.deviceId());
        return generateToken(request);
    }

    /**
     * 최대 기기 수를 넘지 않도록 오래된 기기 세션을 삭제한다.
     * 정렬 기준은 마지막 발급 시각이며, 시각이 없는 이전 형식 세션을 가장 오래된 것으로 본다.
     */
    private void evictOldestSessionsIfFull(String userUuid, String deviceId) {
        List<RefreshTokenStoreDto.GetResponse> sessions = tokenStore.getAll(new RefreshTokenStoreDto.GetRequest(userUuid, null));

        boolean alreadyLoggedIn = sessions.stream().anyMatch(session -> deviceId.equals(session.deviceId()));
        if (alreadyLoggedIn) {
            return; // 같은 기기 재로그인: 세션을 덮어쓰므로 기기 수가 늘지 않는다
        }

        int overflow = sessions.size() - maxDevice + 1; // 새 기기 1대가 들어갈 자리를 만든다
        if (overflow <= 0) {
            return;
        }

        sessions.stream()
                .sorted(Comparator.comparing((RefreshTokenStoreDto.GetResponse session) ->
                        session.issuedAt() != null ? session.issuedAt() : 0L))
                .limit(overflow)
                .forEach(oldest -> {
                    tokenStore.delete(new RefreshTokenStoreDto.DeleteRequest(userUuid, oldest.deviceId()));
                    log.info("최대 로그인 기기 수({}) 초과로 가장 오래된 기기 세션 삭제 userUuid={}, deviceId={}",
                            maxDevice, userUuid, oldest.deviceId());
                });
    }


    /**
     * 토큰 재발급
     * refresh 토큰 서명·만료 검증 → 토큰에서 회원 uuid·deviceId 추출 → Redis 저장 토큰과 비교 → 새 토큰 발급
     */
    public TokenDto.ReIssueResponse reIssue(TokenDto.ReIssueRequest request) {
        RefreshTokenOwner owner = verifyRefreshToken(request.refreshToken());

        // validate 직후 세션이 삭제(로그아웃·강제 로그아웃)될 수 있으므로 값이 없으면 401로 처리
        RefreshTokenStoreDto.GetResponse storeData = tokenStore.get(new RefreshTokenStoreDto.GetRequest(owner.userUuid(), owner.deviceId()))
                .orElseThrow(TokenException::new);
        TokenDto.IssueResponse token = generateToken(
                new TokenDto.IssueRequest(storeData.userId(), owner.userUuid(), owner.deviceId(), storeData.userRole(), storeData.userStatus()));
        accessRecorder.record(storeData.userId());
        return new TokenDto.ReIssueResponse(token);
    }

    /**
     * 현재 기기 로그아웃
     * refresh 토큰을 가진 본인만 그 기기의 세션을 지울 수 있다. (회원 uuid·deviceId는 토큰 안의 값)
     *
     * @return 로그아웃한 계정의 uuid
     */
    public String logout(TokenDto.LogoutRequest request) {
        RefreshTokenOwner owner = verifyRefreshToken(request.refreshToken());
        tokenStore.delete(new RefreshTokenStoreDto.DeleteRequest(owner.userUuid(), owner.deviceId()));
        return owner.userUuid();
    }

    /**
     * 전체 기기 로그아웃
     * 회원 uuid는 요청 본문이 아니라 인증된 사용자 정보(gateway가 access 토큰 검증 후 전달)에서만 받는다.
     */
    public void logoutAll(String authenticatedUserUuid) {
        if (!StringUtils.hasText(authenticatedUserUuid)) {
            throw new UnauthorizedException();
        }
        tokenStore.deleteAll(new RefreshTokenStoreDto.DeleteRequest(authenticatedUserUuid, null));
    }

    /**
     * refresh 토큰 검증: 서명·만료 → 토큰 안의 uuid·deviceId 추출 → Redis 저장 토큰과 일치 확인
     * 하나라도 실패하면 401(TOKEN_INVALID)
     */
    private RefreshTokenOwner verifyRefreshToken(String refreshToken) {
        if (!tokenProvider.validateRefreshToken(refreshToken)) {
            throw new TokenException();
        }

        // 회원 uuid와 deviceId는 서명된 토큰 안의 값만 믿는다
        Jwt jwt = tokenProvider.getRefreshTokenClaims(refreshToken);
        String userUuid = jwt.getSubject();
        String deviceId = jwt.getClaimAsString("deviceId");
        if (!StringUtils.hasText(userUuid) || !StringUtils.hasText(deviceId)) {
            throw new TokenException();
        }

        if (!tokenStore.validate(new RefreshTokenStoreDto.ValidateRequest(userUuid, deviceId, refreshToken))) {
            throw new TokenException();
        }
        return new RefreshTokenOwner(userUuid, deviceId);
    }

    private record RefreshTokenOwner(String userUuid, String deviceId) {
    }

    /**
     * 토큰 생성 메소드
     * 로그인과 토큰 재발급시 모두 accessToken과 refreshToken다시 생성
     * accessToken과 refreshToken 생성 및 redis에 저장
     * @param request
     * @return
     */
    private TokenDto.IssueResponse generateToken(TokenDto.IssueRequest request) {
        String accessToken = tokenProvider.createAccessToken(request);
        String refreshToken = tokenProvider.createRefreshToken(request);
        // refreshToken저장
        // Redis TTL과 응답의 유효 시간은 모두 초 단위
        long refreshTokenExpiresInSeconds = refreshTokenExpiration.toSeconds();
        tokenStore.store(RefreshTokenStoreDto.StoreRequest.from(request, refreshToken, refreshTokenExpiresInSeconds));
        return new TokenDto.IssueResponse(accessToken, "Bearer", accessTokenExpiration.toSeconds(), refreshToken, refreshTokenExpiresInSeconds);
    }
}
