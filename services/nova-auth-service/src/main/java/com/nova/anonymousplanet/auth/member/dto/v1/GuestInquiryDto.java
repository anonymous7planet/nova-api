package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.validation.AgreedYes;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : GuestInquiryDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 1:1 문의의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record GuestInquiryDto() {

    @Schema(name = "GuestInquiryCreateRequest", description = "비회원 문의 요청")
    public record CreateRequest(
            @Schema(description = "분류 (SERVICE: 서비스 이용, SIGNUP: 가입, PARTNERSHIP: 제휴·광고, OTHER: 기타)", example = "SERVICE")
            @NotNull(message = "{violation.inquiry.category.required}")
            GuestInquiryCategoryCode category,
            @Schema(description = "이름 (최대 50자)", example = "김노바")
            @NotBlank(message = "{violation.guestInquiry.name.required}")
            @Size(max = 50, message = "{violation.guestInquiry.name.size}")
            String name,
            @Schema(description = "이메일 (최대 100자). 답변을 메일로 보내지는 않는다", example = "guest@example.com")
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Size(max = 100, message = "{violation.email.size}")
            String email,
            @Schema(description = "제목 (최대 100자)", example = "제휴를 제안드립니다")
            @NotBlank(message = "{violation.inquiry.title.required}")
            @Size(max = 100, message = "{violation.inquiry.title.size}")
            String title,
            @Schema(description = "내용 (최대 2000자)", example = "광고 제휴 담당자와 연락하고 싶습니다.")
            @NotBlank(message = "{violation.inquiry.content.required}")
            @Size(max = 2000, message = "{violation.inquiry.content.size}")
            String content,
            @Schema(description = "조회 비밀번호 (6~20자). 답변을 확인할 때 접수 번호와 함께 쓴다", example = "nova1234")
            @NotBlank(message = "{violation.guestInquiry.password.required}")
            @Size(min = 6, max = 20, message = "{violation.guestInquiry.password.size}")
            String password,
            @Schema(description = "개인정보 수집 동의. Y여야 문의할 수 있다", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.guestInquiry.privacy.must-agree}")
            @AgreedYes(message = "{violation.guestInquiry.privacy.must-agree}")
            YesNoCode privacyAgreedYn
    ) {
        public CreateRequest {
            name = name == null ? null : name.trim();
            email = email == null ? null : email.trim();
            title = title == null ? null : title.trim();
            content = content == null ? null : content.trim();
        }

        /** 로그에 개인정보와 비밀번호가 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "CreateRequest[category=" + category + "]";
        }
    }

    @Schema(name = "GuestInquiryCreateResponse", description = "비회원 문의 접수 결과")
    public record CreateResponse(
            @Schema(description = "접수 번호. 다시 찾을 수 없으므로 화면에 크게 보여 준다", example = "7KQ2-M9XD-R4TA") String inquiryNo,
            @Schema(description = "문의한 일시", example = "2026-12-25 10:00:00") LocalDateTime inquiredAt
    ) {
    }

    @Schema(name = "GuestInquiryLookupRequest", description = "비회원 문의의 답변 확인 요청")
    public record LookupRequest(
            @Schema(description = "접수 번호. 소문자이거나 -가 없어도 된다", example = "7KQ2-M9XD-R4TA")
            @NotBlank(message = "{violation.guestInquiry.inquiryNo.required}")
            @Size(max = 20, message = "{violation.guestInquiry.inquiryNo.size}")
            String inquiryNo,
            @Schema(description = "문의할 때 정한 조회 비밀번호", example = "nova1234")
            @NotBlank(message = "{violation.guestInquiry.password.required}")
            @Size(max = 20, message = "{violation.guestInquiry.password.max}")
            String password
    ) {
        /** 로그에 비밀번호가 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "LookupRequest[]";
        }
    }

    @Schema(name = "GuestInquiryLookupResponse", description = "비회원이 보는 문의와 답변. 글자는 HTML 이 아닌 일반 글자이므로 글자로만 보여 준다")
    public record LookupResponse(
            @Schema(description = "분류 (SERVICE: 서비스 이용, SIGNUP: 가입, PARTNERSHIP: 제휴·광고, OTHER: 기타)", example = "SERVICE") GuestInquiryCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목", example = "제휴를 제안드립니다") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용", example = "광고 제휴 담당자와 연락하고 싶습니다.") String content,
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "ANSWERED") InquiryStatusCode status,
            @Schema(description = "문의한 일시", example = "2026-12-25 10:00:00") LocalDateTime inquiredAt,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "답변. 답변 전이면 null", example = "담당자 메일은 …입니다.") String answer,
            @Schema(description = "답변한 일시. 답변 전이면 null", example = "2026-12-25 11:00:00") LocalDateTime answeredAt
    ) {
    }

    @Schema(name = "GuestInquirySearchRequest", description = "관리자의 비회원 문의 목록 조건")
    public record SearchRequest(
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "RECEIVED")
            InquiryStatusCode status,
            @Schema(description = "분류 (SERVICE, SIGNUP, PARTNERSHIP, OTHER)", example = "SERVICE")
            GuestInquiryCategoryCode category,
            @Schema(description = "문의한 날짜 시작 (포함)", example = "2026-12-01")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @Schema(description = "문의한 날짜 끝 (포함)", example = "2026-12-31")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public SearchRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "GuestInquiryAnswerRequest", description = "비회원 문의 답변 요청")
    public record AnswerRequest(
            @Schema(description = "답변 (최대 2000자). 문의한 사람에게 그대로 보이고, 보낸 뒤에는 고칠 수 없다", example = "제휴 문의 감사합니다.", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.inquiry.answer.required}")
            @Size(max = 2000, message = "{violation.inquiry.answer.size}")
            String answer
    ) {
    }

    @Schema(name = "GuestInquiryAdminSummary", description = "관리자 비회원 문의 목록의 한 줄")
    public record AdminSummary(
            @Schema(description = "문의 번호 (관리자용)", example = "1") Long inquiryId,
            @Schema(description = "접수 번호", example = "7KQ2-M9XD-R4TA") String inquiryNo,
            @Schema(description = "분류 (SERVICE: 서비스 이용, SIGNUP: 가입, PARTNERSHIP: 제휴·광고, OTHER: 기타)", example = "SERVICE") GuestInquiryCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목. 글자로만 보여 준다", example = "제휴를 제안드립니다") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "이름", example = "김노바") String name,
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "RECEIVED") InquiryStatusCode status,
            @Schema(description = "문의한 일시", example = "2026-12-25 10:00:00") LocalDateTime inquiredAt,
            @Schema(description = "답변한 일시. 답변 전이면 null", example = "2026-12-25 11:00:00") LocalDateTime answeredAt,
            @Schema(description = "24시간이 지나도록 답변하지 않았는지", example = "false") boolean overdue
    ) {
    }

    @Schema(name = "GuestInquiryAdminDetail", description = "관리자 비회원 문의 상세")
    public record AdminDetail(
            @Schema(description = "문의 번호 (관리자용)", example = "1") Long inquiryId,
            @Schema(description = "접수 번호", example = "7KQ2-M9XD-R4TA") String inquiryNo,
            @Schema(description = "분류 (SERVICE: 서비스 이용, SIGNUP: 가입, PARTNERSHIP: 제휴·광고, OTHER: 기타)", example = "SERVICE") GuestInquiryCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목. 글자로만 보여 준다", example = "제휴를 제안드립니다") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "이름", example = "김노바") String name,
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "RECEIVED") InquiryStatusCode status,
            @Schema(description = "문의한 일시", example = "2026-12-25 10:00:00") LocalDateTime inquiredAt,
            @Schema(description = "답변한 일시. 답변 전이면 null", example = "2026-12-25 11:00:00") LocalDateTime answeredAt,
            @Schema(description = "24시간이 지나도록 답변하지 않았는지", example = "false") boolean overdue,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "이메일", example = "guest@example.com") String email,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용. 글자로만 보여 준다", example = "광고 제휴 담당자와 연락하고 싶습니다.") String content,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "답변. 답변 전이면 null", example = "제휴 문의 감사합니다.") String answer,
            @Schema(description = "답변한 관리자의 아이디. 답변 전이면 null", example = "manager01") String answeredBy
    ) {
    }
}
