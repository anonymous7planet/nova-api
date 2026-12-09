package com.nova.anonymousplanet.auth.dto.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : AdminSessionDto
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 관리자 세션 관리(로그인 기기 조회·강제 로그아웃) 요청·응답 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminSessionDto() {

    /**
     * 로그인된 기기 정보 (refresh 토큰 값은 절대 내보내지 않는다)
     */
    public record SessionResponse(
        String deviceId,
        LocalDateTime lastIssuedAt   // 마지막 발급(로그인·재발급) 시각. 이전 형식 세션이면 null
    ) {
        public static SessionResponse from(RefreshTokenStoreDto.GetResponse session) {
            LocalDateTime lastIssuedAt = session.issuedAt() == null ? null
                    : LocalDateTime.ofInstant(Instant.ofEpochMilli(session.issuedAt()), ZoneId.systemDefault());
            return new SessionResponse(session.deviceId(), lastIssuedAt);
        }
    }

    /**
     * 강제 로그아웃 요청 (사유는 기록용으로 필수)
     */
    public record ForceLogoutRequest(
        @NotBlank(message = "강제 로그아웃 사유는 필수입니다.")
        @Size(max = 200, message = "강제 로그아웃 사유는 200자 이하로 입력해주세요.")
        String reason
    ) {
    }
}
