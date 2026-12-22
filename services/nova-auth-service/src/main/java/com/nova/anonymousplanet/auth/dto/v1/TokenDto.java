package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : TokenDto
 * author : Jinhong Min
 * date : 2025-11-04
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-04      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      refreshToken 길이 제한(@Size) 추가
 * 2026-12-22      Jinhong Min      검증 문구를 메시지 키({violation.*})로 변경 (4개 언어)
 * ==============================================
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

    @Schema(description = "발급한 토큰 정보")
    public record IssueResponse(
        @Schema(description = "API 호출에 쓰는 access 토큰 (JWT). Authorization: Bearer 헤더로 보낸다", example = "eyJhbGciOiJSUzI1NiJ9...")
        String accessToken,     // 실제 API 호출에 사용될 Access Token (JWT)
        @Schema(description = "토큰 종류. 항상 Bearer", example = "Bearer")
        String tokenType,       // 토큰 유형 (항상 "Bearer"로 설정)
        @Schema(description = "access 토큰 남은 유효 시간 (초)", example = "1800")
        long expiresIn,         // Access Token의 남은 유효 시간 (초 단위)
        @Schema(description = "access 토큰 재발급에 쓰는 refresh 토큰", example = "eyJhbGciOiJSUzI1NiJ9...")
        String refreshToken,    // Access Token 만료 시 재발급에 사용될 Refresh Token
        @Schema(description = "refresh 토큰 남은 유효 시간 (초)", example = "1209600")
        long refreshTokenExpiresIn // Refresh Token의 남은 유효 시간 (초 단위)
    ) {}

    /**
     * 토큰 재발급 요청
     * 회원 uuid와 deviceId는 refresh 토큰 안에 들어 있으므로 따로 받지 않는다. (다른 회원 uuid로 조작하는 것을 막는다)
     */
    @Schema(description = "토큰 재발급 요청")
    public record ReIssueRequest(
        @NotBlank(message = "{violation.refreshToken.required}")
        @Schema(description = "로그인·재발급 때 받은 refresh 토큰", example = "eyJhbGciOiJSUzI1NiJ9...", requiredMode = Schema.RequiredMode.REQUIRED)
        @Size(max = 2048, message = "{violation.refreshToken.size}")
        String refreshToken
    ) {
    }

    @Schema(description = "토큰 재발급 응답")
    public record ReIssueResponse(
        @Schema(description = "새로 발급한 토큰 정보")
        IssueResponse tokenInfo
    ) {
    }

    /**
     * 현재 기기 로그아웃 요청
     * 회원 uuid와 deviceId는 refresh 토큰 안의 값을 쓴다.
     */
    @Schema(description = "현재 기기 로그아웃 요청")
    public record LogoutRequest(
        @NotBlank(message = "{violation.refreshToken.required}")
        @Schema(description = "로그아웃할 기기의 refresh 토큰", example = "eyJhbGciOiJSUzI1NiJ9...", requiredMode = Schema.RequiredMode.REQUIRED)
        @Size(max = 2048, message = "{violation.refreshToken.size}")
        String refreshToken
    ) {
    }
}
