package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 소개팅 신청 DTO. 관리자 심사 요청·응답은 SignupApprovalDto 를 함께 쓴다 */
public record DatingApplicationDto() {

    @Schema(description = "내 소개팅 신청")
    public record MyApplication(
            @Schema(description = "신청 상태. 신청한 적이 없으면 null", example = "WAITING") ApplicationStatusCode status,
            @Schema(description = "심사 없이 소개팅을 켤 수 있는지 (승인받았고, 끈 지 6개월 안)") boolean approved,
            @Schema(description = "반려 종류. 반려됐을 때만", example = "RETRY") RejectTypeCode rejectType,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "반려 사유. 반려됐을 때만") String rejectedReason,
            @Schema(description = "신청 일시") LocalDateTime appliedAt,
            @Schema(description = "다시 신청할 수 있는 날. 30일 반려일 때만") LocalDate reapplyAvailableOn,
            @Schema(description = "영구 반려 이의 상태") AppealStatusCode appealStatus
    ) {
        public static MyApplication from(MemberApplicationEntity application, boolean approved) {
            if (application == null) {
                return new MyApplication(null, approved, null, null, null, null, null);
            }
            boolean rejected = application.getStatus() == ApplicationStatusCode.REJECTED;
            return new MyApplication(application.getVisibleStatus(), approved, rejected ? application.getRejectType() : null,
                    rejected ? application.getReason() : null, application.getCreatedAt(),
                    rejected ? application.getReapplyAvailableOn() : null, rejected ? application.getAppealStatus() : null);
        }
    }
}
