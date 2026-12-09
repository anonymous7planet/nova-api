package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.validation.constraints.NotBlank;

/*
  projectName : nova-api
  packageName : com.nova.anonymousplanet.auth.dto
  fileName : TokenDto
  author : Jinhong Min
  date : 2025-11-04
  description : 
  ==============================================
  DATE            AUTHOR          NOTE
  ----------------------------------------------
  2025-11-04      Jinhong Min      최초 생성
  ==============================================
 */
public record TokenDto() {

    public record IssueRequest(
        Long userId,
        String userUuid,
        String deviceId,
        UserRoleCode role,
        UserStatusCode userStatus
    ) {
    }

    public record IssueResponse(
        String accessToken,     // 실제 API 호출에 사용될 Access Token (JWT)
        String tokenType,       // 토큰 유형 (항상 "Bearer"로 설정)
        long expiresIn,         // Access Token의 남은 유효 시간 (초 단위)
        String refreshToken,    // Access Token 만료 시 재발급에 사용될 Refresh Token
        long refreshTokenExpiresIn // Refresh Token의 남은 유효 시간 (초 단위)
    ) {}

    /**
     * 토큰 재발급 요청
     * 회원 uuid와 deviceId는 refresh 토큰 안에 들어 있으므로 따로 받지 않는다. (다른 회원 uuid로 조작하는 것을 막는다)
     */
    public record ReIssueRequest(
        @NotBlank(message = "refreshToken은 필수 값 입니다.")
        String refreshToken
    ) {
    }

    public record ReIssueResponse(
        IssueResponse tokenInfo
    ) {
    }

    /**
     * 현재 기기 로그아웃 요청
     * 회원 uuid와 deviceId는 refresh 토큰 안의 값을 쓴다.
     */
    public record LogoutRequest(
        @NotBlank(message = "refreshToken은 필수 값 입니다.")
        String refreshToken
    ) {
    }
}
