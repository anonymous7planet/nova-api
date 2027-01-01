package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.InquiryCategoryCode;
import com.nova.anonymousplanet.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.member.entity.InquiryFileEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : InquiryDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record InquiryDto() {

    @Schema(name = "InquiryCreateRequest", description = "문의 요청 (multipart/form-data 의 항목). 첨부 파일은 files 로 따로 보낸다")
    public record CreateRequest(
            @Schema(description = "종류 (ACCOUNT: 계정, MATCHING: 매칭·채팅, REPORT: 신고·제재, ERROR: 오류, OTHER: 기타)", example = "ERROR")
            @NotNull(message = "{violation.inquiry.category.required}")
            InquiryCategoryCode category,
            @Schema(description = "제목 (최대 100자)", example = "사진이 올라가지 않아요")
            @NotBlank(message = "{violation.inquiry.title.required}")
            @Size(max = 100, message = "{violation.inquiry.title.size}")
            String title,
            @Schema(description = "내용 (최대 2000자)", example = "프로필 사진을 올리면 오류가 나옵니다.")
            @NotBlank(message = "{violation.inquiry.content.required}")
            @Size(max = 2000, message = "{violation.inquiry.content.size}")
            String content,
            @Schema(description = "첨부 파일 (선택, 최대 3개). 개당 10MB 까지")
            List<MultipartFile> files
    ) {
        public CreateRequest {
            title = title == null ? null : title.trim();
            content = content == null ? null : content.trim();
        }
    }

    @Schema(name = "InquiryPageRequest", description = "내 문의 목록 조건")
    public record PageRequest(
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public PageRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "InquirySearchRequest", description = "관리자의 문의 목록 조건")
    public record SearchRequest(
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "RECEIVED")
            InquiryStatusCode status,
            @Schema(description = "종류 (ACCOUNT, MATCHING, REPORT, ERROR, OTHER)", example = "ERROR")
            InquiryCategoryCode category,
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

    @Schema(name = "InquiryAnswerRequest", description = "문의 답변 요청")
    public record AnswerRequest(
            @Schema(description = "답변 (최대 2000자). 회원에게 그대로 보이고, 보낸 뒤에는 고칠 수 없다", example = "앱을 최신 버전으로 올린 뒤 다시 시도해 주세요.", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.inquiry.answer.required}")
            @Size(max = 2000, message = "{violation.inquiry.answer.size}")
            String answer
    ) {
    }

    @Schema(name = "InquirySummary", description = "문의 목록의 한 줄")
    public record Summary(
            @Schema(description = "문의 번호", example = "1") Long inquiryId,
            @Schema(description = "종류", example = "ERROR") InquiryCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목. HTML 이 아닌 일반 글자이므로 글자로만 보여 준다", example = "사진이 올라가지 않아요") String title,
            @Schema(description = "상태 (RECEIVED: 답변 전, ANSWERED: 답변 완료)", example = "RECEIVED") InquiryStatusCode status,
            @Schema(description = "문의한 일시", example = "2026-12-25 10:00:00") LocalDateTime inquiredAt,
            @Schema(description = "답변한 일시. 답변 전이면 null", example = "2026-12-25 11:00:00") LocalDateTime answeredAt
    ) {
    }

    @Schema(name = "InquiryDetail", description = "문의 상세")
    public record Detail(
            @Schema(description = "목록과 같은 기본 정보") Summary summary,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용. HTML 이 아닌 일반 글자이므로 글자로만 보여 준다", example = "프로필 사진을 올리면 오류가 나옵니다.") String content,
            @Schema(description = "첨부 파일") List<FileResponse> files,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "답변. 답변 전이면 null", example = "앱을 최신 버전으로 올린 뒤 다시 시도해 주세요.") String answer
    ) {
    }

    @Schema(name = "InquiryAdminSummary", description = "관리자 문의 목록의 한 줄")
    public record AdminSummary(
            @Schema(description = "문의 기본 정보") Summary inquiry,
            @Schema(description = "문의한 회원") Member member,
            @Schema(description = "24시간이 지나도록 답변하지 않았는지", example = "false") boolean overdue
    ) {
    }

    @Schema(name = "InquiryAdminDetail", description = "관리자 문의 상세")
    public record AdminDetail(
            @Schema(description = "문의 내용과 답변") Detail inquiry,
            @Schema(description = "문의한 회원") Member member,
            @Schema(description = "24시간이 지나도록 답변하지 않았는지", example = "false") boolean overdue,
            @Schema(description = "답변한 관리자의 아이디. 답변 전이면 null", example = "manager01") String answeredBy
    ) {
    }

    @Schema(name = "InquiryMember", description = "문의한 회원")
    public record Member(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "가린 이름. 개인정보를 지운 회원이면 null", example = "홍*동") String name,
            @Schema(description = "회원 상태", example = "NORMAL") UserStatusCode status
    ) {
    }

    @Schema(name = "InquiryFileResponse", description = "문의 첨부 파일")
    public record FileResponse(
            @Schema(description = "파일 번호", example = "1") Long fileId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "회원이 올린 파일 이름. 내려받을 때 쓰고, 화면에는 글자로만 보여 준다", example = "오류화면.png") String fileName,
            @Schema(description = "화면에 이미지로 보여 줄 수 있는지. false 면 내려받기만 한다", example = "true") boolean image,
            @Schema(description = "파일 크기 (바이트)", example = "204800") Long size,
            @Schema(description = "파일 주소. 로그인 토큰을 함께 보내야 한다 (img 태그 대신 fetch 로 받아 표시)",
                    example = "/api/member/v1/inquiries/1/files/1") String url
    ) {
        /** @param admin 관리자 화면에 줄 주소인지 */
        public static FileResponse from(InquiryFileEntity file, boolean admin) {
            return new FileResponse(file.getId(), file.getOriginalName(), file.isImage(), file.getFileSize(),
                    "/api/member/v1/" + (admin ? "admin/" : "") + "inquiries/" + file.getInquiryId() + "/files/" + file.getId());
        }
    }
}
