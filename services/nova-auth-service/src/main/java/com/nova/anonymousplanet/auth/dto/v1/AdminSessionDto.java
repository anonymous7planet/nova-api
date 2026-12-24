package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.security.activity.ActivityReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import io.swagger.v3.oas.annotations.media.Schema;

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
 * 2026-12-22      Jinhong Min      검증 문구를 메시지 키({violation.*})로 변경 (4개 언어)
 * ==============================================
 */
public record AdminSessionDto() {

    /**
     * 로그인된 기기 정보 (refresh 토큰 값은 절대 내보내지 않는다)
     */
    @Schema(description = "로그인된 기기 정보")
    public record SessionResponse(
        @Schema(description = "기기 ID", example = "device-1234")
        String deviceId,
        @Schema(description = "마지막 토큰 발급(로그인·재발급) 시각. 예전 형식 세션이면 null", example = "2026-12-22T10:30:00")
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
    @Schema(description = "강제 로그아웃 요청")
    public record ForceLogoutRequest(
        @NotBlank(message = "{violation.reason.required}")
        @Size(max = 200, message = "{violation.reason.size}")
        @Schema(description = "강제 로그아웃 사유 (기록용, 최대 200자)", example = "부정 사용 신고 접수", requiredMode = Schema.RequiredMode.REQUIRED)
        String reason
    ) implements ActivityReason {
    }
}
