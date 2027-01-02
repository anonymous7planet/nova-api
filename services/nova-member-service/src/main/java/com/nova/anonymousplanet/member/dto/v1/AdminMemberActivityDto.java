package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import com.nova.anonymousplanet.member.constant.*;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : AdminMemberActivityDto
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 상세의 활동 정보
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminMemberActivityDto() {

    @Schema(name = "MemberActivities", description = "회원의 활동 정보. 글자는 HTML 이 아닌 일반 글자다")
    public record Response(
            @Schema(description = "이상형. 저장한 적이 없으면 모든 값이 비어 있다") PreferenceDto.Preference preference,
            @Schema(description = "이상형이 필수인 회원(소개팅·맞선)인지") boolean preferenceRequired,
            @Schema(description = "가입 승인 기록 (최신 순)") List<SignupApprovalDto.ApplicationResponse> signupApplications,
            @Schema(description = "소개팅 승인 기록 (최신 순)") List<SignupApprovalDto.ApplicationResponse> datingApplications,
            @Schema(description = "맞선 승인 기록 (최신 순)") List<SignupApprovalDto.ApplicationResponse> matchApplications,
            @Schema(description = "소개·친구 횟수") Counts counts,
            @Schema(description = "이 회원이 한 신고") List<Report> reportsMade,
            @Schema(description = "이 회원이 받은 신고") List<Report> reportsReceived,
            @Schema(description = "제재") List<Sanction> sanctions,
            @Schema(description = "문의") List<Inquiry> inquiries,
            @Schema(description = "설문 답. 매니저에게는 null") List<SurveyAnswer> surveyAnswers
    ) {
    }

    @Schema(name = "MemberActivityCounts")
    public record Counts(
            @Schema(description = "소개받은 수") long recommendations,
            @Schema(description = "보낸 친구 요청") long friendRequestsSent,
            @Schema(description = "받은 친구 요청") long friendRequestsReceived,
            @Schema(description = "지금 친구") long friends,
            @Schema(description = "차단한 수") long blocks
    ) {
    }

    @Schema(name = "MemberActivityReport")
    public record Report(
            @Schema(description = "신고 번호") Long reportId,
            @Schema(description = "사유 코드") ReportReasonCode reason,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "신고 내용") String description,
            @Schema(description = "처리 상태") ReportStatusCode status,
            @Schema(description = "신고 일시") LocalDateTime reportedAt
    ) {
    }

    @Schema(name = "MemberActivitySanction")
    public record Sanction(
            @Schema(description = "제재 번호") Long sanctionId,
            @Schema(description = "종류") SanctionTypeCode type,
            @Schema(description = "위반 사유") ReportReasonCode violation,
            @Schema(description = "위반 점수") Integer points,
            @Schema(description = "시작") LocalDateTime startedAt,
            @Schema(description = "끝. 없으면 null") LocalDateTime endsAt,
            @Schema(description = "취소 일시. 취소하지 않았으면 null") LocalDateTime cancelledAt
    ) {
    }

    @Schema(name = "MemberActivityInquiry")
    public record Inquiry(
            @Schema(description = "문의 번호") Long inquiryId,
            @Schema(description = "종류") InquiryCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "제목") String title,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "내용") String content,
            @Schema(description = "문의 일시") LocalDateTime inquiredAt,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "답변") String answer,
            @Schema(description = "답변 일시") LocalDateTime answeredAt
    ) {
    }

    @Schema(name = "MemberActivitySurveyAnswer")
    public record SurveyAnswer(
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "문항") String question,
            @Schema(description = "고른 번호. 주관식이면 null") Integer choiceNo,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "고른 보기 글 (한국어). 주관식이면 null") String choiceText,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "주관식 답. 객관식이면 null") String answerText,
            @Schema(description = "답한 날") LocalDate answeredOn
    ) {
    }
}
