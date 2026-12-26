package com.nova.anonymousplanet.auth.member.dto.v1;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : AdminTodoDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자가 지금 처리할 일의 개수. 회원 정보는 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminTodoDto() {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(name = "AdminTodoResponse", description = "관리자가 지금 처리할 일의 개수. 권한이 모자라 처리할 수 없는 일은 항목이 없다")
    public record TodoResponse(
            @Schema(description = "1차 검토를 기다리는 신고 수", example = "3") long receivedReports,
            @Schema(description = "2차 확인을 기다리는 신고 수. 관리자 이상에게만 있다", example = "1") Long reviewedReports,
            @Schema(description = "가입 승인을 기다리는 회원 수 (반려한 회원은 뺀다)", example = "5") long waitingApprovals,
            @Schema(description = "영구 정지할지 결정을 기다리는 제재 수 (취소한 것은 뺀다). 최고관리자에게만 있다", example = "0") Long permanentReviews,
            @Schema(description = "답변하지 않은 고객센터 문의 수", example = "2") long unansweredInquiries,
            @Schema(description = "답변하지 않은 비회원 문의 수", example = "1") long unansweredGuestInquiries
    ) {
    }
}
