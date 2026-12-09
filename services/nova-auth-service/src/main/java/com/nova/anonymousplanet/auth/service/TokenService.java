package com.nova.anonymousplanet.auth.service;



import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.exception.token.TokenException;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.auth.service.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.application.service
 * fileName : TokenService
 * author : Jinhong Min
 * date : 2025-05-16
 * description : 토큰 발급, 재발급, 제거 정의
 * userUuid 프론트에 저장
 * devicedId localStorage저장
 * refershToken cookie저장
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-05-16      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      재발급 시 Redis 세션이 없으면 401 처리, 세션 무효화 규칙 문서화
 * 2026-12-09      Jinhong Min      만료 시간을 Duration으로 변경, Redis TTL과 응답 유효 시간을 초 단위로 수정
 * ==============================================
 *
 * [세션 무효화 규칙]
 * 재발급(reIssue)은 DB를 조회하지 않고 Redis 세션(userId, role, status)만 믿는다.
 * 따라서 회원의 상태(정지·탈퇴 등)나 권한이 바뀌면, 바꾸는 쪽에서 반드시 그 회원의 Redis 세션을 모두 삭제해야 한다.
 * - auth 서비스 안에서 변경: 변경 로직에서 JwtRefreshTokenStore.deleteAll(new DeleteRequest(userUuid, null)) 호출
 * - 다른 서비스에서 변경: Kafka 이벤트를 발행하고 auth 서비스가 수신해 삭제
 * 세션이 삭제되면 다음 재발급은 401이 되고, 재로그인 시 login()에서 DB 상태를 검사한다.
 * 이미 발급된 access 토큰은 만료될 때까지 유효하므로 access 토큰 유효 시간은 짧게 유지한다.
 **/
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtTokenProvider tokenProvider;
    private final JwtRefreshTokenStore tokenStore;

    // 설정값이 숫자만 있으면 밀리초로 해석된다. (예: 900000 = 15분)
    @Value("${nova.auth.jwt.access-token.expiration}")
    private Duration accessTokenExpiration;

    @Value("${nova.auth.jwt.refresh-token.expiration}")
    private Duration refreshTokenExpiration;


    public TokenDto.IssueResponse Issue(TokenDto.IssueRequest request) {
        return generateToken(request);
    }


    public TokenDto.ReIssueResponse reIssue(String refreshToken, TokenDto.ReIssueRequest request) {
        // 유효한 refreshToken인지 확인
        boolean tokenValid = tokenProvider.validateRefreshToken(refreshToken);
        if(!tokenValid) {
            throw new TokenException();
        }

        // redis에 토큰 정보 저장되어있는지 확인
        boolean storeValid = tokenStore.validate(RefreshTokenStoreDto.ValidateRequest.from(refreshToken, request));
        if(!storeValid) {
            throw new TokenException();
        }
        // validate 직후 세션이 삭제(로그아웃·강제 로그아웃)될 수 있으므로 값이 없으면 401로 처리
        RefreshTokenStoreDto.GetResponse storeData = tokenStore.get(new RefreshTokenStoreDto.GetRequest(request.userUuid(), request.deviceId()))
                .orElseThrow(TokenException::new);
        return new TokenDto.ReIssueResponse(generateToken(
            new TokenDto.IssueRequest(storeData.userId(), request.userUuid(), request.deviceId(), storeData.userRole(), storeData.userStatus())
        ));
    }

    public void deleteToken(String deviceId, TokenDto.DeleteRequest request) {
        boolean valid = tokenStore.validate(new RefreshTokenStoreDto.ValidateRequest(request.userUuid(), deviceId, request.refreshToken()));
        if(!valid){
            // 검증 실패
            throw new TokenException();
        }
        tokenStore.delete(new RefreshTokenStoreDto.DeleteRequest(request.userUuid(), deviceId));
    }

    public void deleteAllToken(TokenDto.DeleteRequest request) {
        tokenStore.deleteAll(new RefreshTokenStoreDto.DeleteRequest(request.userUuid(), null));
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
