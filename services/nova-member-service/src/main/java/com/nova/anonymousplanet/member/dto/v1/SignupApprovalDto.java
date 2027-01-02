package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.RejectCategoryCode;
import java.util.Map;
import java.util.List;
import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : SignupApprovalDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인·반려 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SignupApprovalDto() {

    @Schema(description = "가입 반려 요청")
    public record RejectRequest(
            @NotBlank(message = "{violation.rejectReason.required}")
            @Size(max = 200, message = "{violation.rejectReason.size}")
            @Schema(description = "반려 사유 (최대 200자). 회원에게 그대로 보인다", example = "얼굴이 보이는 사진으로 바꿔 주세요", requiredMode = Schema.RequiredMode.REQUIRED)
            String reason,
            @Schema(description = "반려 종류. 없으면 RETRY(바로 재신청). 매니저가 DAYS30·PERMANENT 를 고르면 관리자에게 올라간다", example = "RETRY") RejectTypeCode type,
            @Size(max = 500, message = "{violation.managerOpinion.size}")
            @Schema(description = "관리자에게 올릴 때의 의견 (최대 500자). 매니저가 30일·영구를 고르면 필수", example = "다른 사람 사진으로 보입니다") String opinion,
            @Schema(description = "반려 사유 분류 (FACE_NOT_VISIBLE, NICKNAME, INTRODUCTION_SHORT, PHOTO_REQUIREMENT, INFO_MISMATCH, FALSE_INFO, CONTACT_AD, "
                    + "INAPPROPRIATE_PHOTO, STOLEN_PHOTO, BANNED_HISTORY, FORGED_DOCUMENT, MARRIED, OTHER)", example = "FACE_NOT_VISIBLE") RejectCategoryCode category
    ) implements ActivityReason {
    }

    @Schema(description = "올라온 반려의 결정 요청 (관리자)")
    public record DecisionRequest(
            @NotNull(message = "{violation.decision.required}")
            @Schema(description = "UPHOLD: 그대로 반려, CHANGE: 종류 바꿔 반려, APPROVE: 승인, RETURN: 매니저에게 돌려보냄", example = "UPHOLD", requiredMode = Schema.RequiredMode.REQUIRED)
            Decision decision,
            @Schema(description = "CHANGE 일 때 바꿀 종류", example = "DAYS30") RejectTypeCode type,
            @Size(max = 500, message = "{violation.decisionNote.size}")
            @Schema(description = "이유 (최대 500자). UPHOLD 가 아니면 필수", example = "도용 근거가 부족합니다") String note
    ) implements ActivityReason {
        @Override
        public String reason() {
            return note;
        }
    }

    public enum Decision { UPHOLD, CHANGE, APPROVE, RETURN }

    public enum AssigneeFilter { ME, NONE, OTHER }

    /** FIRST: 처음 신청, AGAIN: 다시 신청 */
    public enum AttemptFilter { FIRST, AGAIN }

    @Schema(description = "영구 반려 이의")
    public record AppealRequest(
            @NotBlank(message = "{violation.appealContent.required}")
            @Size(max = 1000, message = "{violation.appealContent.size}")
            @Schema(description = "이의 내용 (최대 1000자)", example = "본인 사진이 맞습니다", requiredMode = Schema.RequiredMode.REQUIRED) String content
    ) {
    }

    @Schema(description = "이의 처리 요청 (관리자)")
    public record AppealDecisionRequest(
            @NotNull(message = "{violation.decision.required}")
            @Schema(description = "true 면 받아들여 승인한다", example = "true", requiredMode = Schema.RequiredMode.REQUIRED) Boolean accept
    ) {
    }

    @Schema(description = "내 가입 승인 상태")
    public record MyApproval(
            @Schema(description = "승인 상태 (WAITING: 승인 대기, REJECTED: 반려, APPROVED: 승인됨)", example = "REJECTED") SignupApprovalCode approval,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "반려 사유. 반려됐을 때만 있다. 글자로만 보여 준다", example = "얼굴이 보이는 사진으로 바꿔 주세요") String rejectedReason,
            @Schema(description = "반려 일시. 반려됐을 때만 있다", example = "2026-12-26 10:00:00") LocalDateTime rejectedAt,
            @Schema(description = "반려 종류. 반려됐을 때만 있다", example = "RETRY") RejectTypeCode rejectType,
            @Schema(description = "다시 신청할 수 있는 날. 30일 반려일 때만 있다", example = "2027-01-25") LocalDate reapplyAvailableOn,
            @Schema(description = "영구 반려 이의 상태. 이의를 냈을 때만 있다", example = "WAITING") AppealStatusCode appealStatus
    ) {
        public static MyApproval from(UserProfileEntity profile, MemberApplicationEntity application) {
            boolean rejected = profile.getApproval() == SignupApprovalCode.REJECTED && application != null;
            return new MyApproval(profile.getApproval(), profile.getRejectedReason(), profile.getRejectedAt(),
                    rejected ? application.getRejectType() : null, rejected ? application.getReapplyAvailableOn() : null,
                    rejected ? application.getAppealStatus() : null);
        }
    }

    @Schema(description = "심사 상세: 이전 신청 기록")
    public record ReviewResponse(
            @Schema(description = "내가 처리할 수 있는지. false 면 다른 관리자가 보고 있다") boolean editable,
            @Schema(description = "신청 기록 (최근 것부터)") List<ApplicationResponse> applications,
            @Schema(description = "지난번 반려 때와 달라진 항목. NICKNAME, REGION, PHOTO, HOBBY, INTRODUCTION, HEIGHT, BODY_TYPE, MBTI, BLOOD_TYPE, JOB, INCOME, "
                    + "EDUCATION, COMPANY, RELIGION, SMOKING, DRINKING, FAMILY. 처음 신청이거나 비교할 기록이 없으면 null", example = "[\"PHOTO\"]") List<String> changedItems,
            @Schema(description = "담당자 \"이름(아이디)\". 없으면 null", example = "홍길동(manager01)") String assignee,
            @Schema(description = "같은 본인인증으로 만들었던 다른 계정의 기록. 없으면 빈 목록") List<PastAccountResponse> pastAccounts,
            @Schema(description = "지난 반려 때의 사진 파일 이름. /v1/admin/members/{userUuid}/previous-images/{fileName} 로 본다. 없으면 빈 목록") List<String> previousPhotos
    ) {
    }

    @Schema(description = "같은 본인인증의 과거 계정")
    public record PastAccountResponse(
            @Schema(description = "가입 일시") LocalDateTime joinedAt,
            @Schema(description = "탈퇴 일시. 탈퇴하지 않았으면 null") LocalDateTime withdrawnAt,
            @Schema(description = "그 계정의 신청 기록 (모든 단계, 최근 것부터)") List<ApplicationResponse> applications
    ) {
    }

    @Schema(description = "신청 한 건")
    public record ApplicationResponse(
            @Schema(description = "몇 번째 신청인지", example = "2") int attemptNo,
            @Schema(description = "상태", example = "ESCALATED") ApplicationStatusCode status,
            @Schema(description = "반려 종류", example = "PERMANENT") RejectTypeCode rejectType,
            @Schema(description = "반려 사유 분류") RejectCategoryCode rejectCategory,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "반려 사유") String reason,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "매니저 의견") String managerOpinion,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "관리자 결정 이유") String decisionNote,
            @Schema(description = "신청 일시") LocalDateTime appliedAt,
            @Schema(description = "결정 일시") LocalDateTime decidedAt,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "이의 내용") String appealContent,
            @Schema(description = "이의 상태") AppealStatusCode appealStatus
    ) {
        public static ApplicationResponse from(MemberApplicationEntity a) {
            return new ApplicationResponse(a.getAttemptNo(), a.getStatus(), a.getRejectType(), a.getRejectCategory(), a.getReason(), a.getManagerOpinion(),
                    a.getDecisionNote(), a.getCreatedAt(), a.getDecidedAt(), a.getAppealContent(), a.getAppealStatus());
        }
    }

    @Schema(description = "승인 신청 목록의 조건")
    public record SearchRequest(
            @Schema(description = "상태. 없으면 WAITING (심사 대기)", example = "ESCALATED") ApplicationStatusCode status,
            @Schema(description = "true 면 상태와 관계없이 처리를 기다리는 이의만", example = "false") Boolean appealOnly,
            @Schema(description = "담당자 (ME: 나, NONE: 없음, OTHER: 다른 관리자). 없으면 모두", example = "ME") AssigneeFilter assignee,
            @Schema(description = "신청 횟수 (FIRST: 처음, AGAIN: 다시 신청). 없으면 모두", example = "AGAIN") AttemptFilter attempt,
            @Schema(description = "만 나이 시작 (포함, 한국 날짜)", example = "24")
            @Min(value = 0, message = "{violation.member.age.range}") @Max(value = 120, message = "{violation.member.age.range}") Integer minAge,
            @Schema(description = "만 나이 끝 (포함, 한국 날짜)", example = "30")
            @Min(value = 0, message = "{violation.member.age.range}") @Max(value = 120, message = "{violation.member.age.range}") Integer maxAge,
            @Min(value = 0, message = "{violation.page.min}") @Schema(description = "쪽 번호 (0부터)", example = "0") Integer page,
            @Min(value = 1, message = "{violation.size.min}") @Max(value = 100, message = "{violation.size.max}") @Schema(description = "한 쪽 크기", example = "20") Integer size
    ) {
        public SearchRequest {
            status = status == null ? ApplicationStatusCode.WAITING : status;
            appealOnly = appealOnly != null && appealOnly;
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(description = "승인 신청 목록")
    public record ListResponse(
            @Schema(description = "상태별 건수") Map<ApplicationStatusCode, Long> counts,
            @Schema(description = "전체 건수") long totalElements,
            @Schema(description = "신청 목록 (먼저 신청한 것부터)") List<Item> content
    ) {
    }

    @Schema(description = "승인 신청 목록의 한 줄")
    public record Item(
            @Schema(description = "회원 uuid") String userUuid,
            @Schema(description = "닉네임") String nickname,
            @Schema(description = "몇 번째 신청인지") int attemptNo,
            @Schema(description = "상태") ApplicationStatusCode status,
            @Schema(description = "반려 종류") RejectTypeCode rejectType,
            @Schema(description = "이의 상태") AppealStatusCode appealStatus,
            @Schema(description = "신청 일시") LocalDateTime appliedAt,
            @Schema(description = "담당자 \"이름(아이디)\". 없으면 null") String assignee,
            @Schema(description = "담당자나 최고관리자가 지금 열어 보고 있는지 (심사 중)", example = "false") boolean inReview,
            @Schema(description = "만 나이 (한국 날짜). 생년월일이 없으면 null", example = "27") Integer age
    ) {
    }

    @Schema(name = "ApplicationAssignee", description = "담당자로 고를 수 있는 계정")
    public record Assignee(@Schema(description = "아이디") String loginId, @Schema(description = "이름") String name,
                           @Schema(description = "등급") com.nova.anonymousplanet.core.constant.UserRoleCode role) {
    }

    @Schema(name = "ApplicationAssigneeRequest")
    public record AssigneeRequest(
            @NotBlank(message = "{violation.loginId.required}") @Size(max = 20, message = "{violation.loginId.size}")
            @Schema(description = "새 담당자 아이디", example = "manager01") String loginId
    ) {
    }
}
