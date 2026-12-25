package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : SignupApprovalDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인제 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SignupApprovalDto() {

    @Schema(description = "가입 승인제 설정")
    public record SettingResponse(
            @Schema(description = "승인제를 쓰는지. false면 가입하면 바로 정상 회원이 된다", example = "false") boolean required
    ) {
    }

    @Schema(description = "가입 승인제 켜기·끄기 요청")
    public record SettingRequest(
            @NotNull(message = "{violation.approvalRequired.required}")
            @Schema(description = "true: 켜기, false: 끄기", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
            Boolean required
    ) {
    }

    @Schema(description = "가입 반려 요청")
    public record RejectRequest(
            @NotBlank(message = "{violation.rejectReason.required}")
            @Size(max = 200, message = "{violation.rejectReason.size}")
            @Schema(description = "반려 사유 (최대 200자). 회원에게 그대로 보인다", example = "얼굴이 보이는 사진으로 바꿔 주세요", requiredMode = Schema.RequiredMode.REQUIRED)
            String reason
    ) implements ActivityReason {
    }

    @Schema(description = "내 가입 승인 상태")
    public record MyApproval(
            @Schema(description = "승인 상태 (WAITING: 승인 대기, REJECTED: 반려, APPROVED: 승인됨)", example = "REJECTED") SignupApprovalCode approval,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "반려 사유. 반려됐을 때만 있다. 글자로만 보여 준다", example = "얼굴이 보이는 사진으로 바꿔 주세요") String rejectedReason,
            @Schema(description = "반려 일시. 반려됐을 때만 있다", example = "2026-12-26 10:00:00") LocalDateTime rejectedAt
    ) {
        public static MyApproval from(UserProfileEntity profile) {
            return new MyApproval(profile.getApproval(), profile.getRejectedReason(), profile.getRejectedAt());
        }
    }
}
