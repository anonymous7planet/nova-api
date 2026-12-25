package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : FaqDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ)의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record FaqDto() {

    @Schema(name = "FaqSaveRequest", description = "FAQ 등록·수정. 수정은 모든 값을 통째로 바꾼다")
    public record SaveRequest(
            @Schema(description = "노출할 사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_WEB")
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "분류 (SERVICE: 서비스 소개, ACCOUNT: 가입·계정, MATCHING: 매칭, SAFETY: 안전·신고, OTHER: 기타)", example = "SERVICE")
            @NotNull(message = "{violation.faq.category.required}")
            FaqCategoryCode category,
            @Schema(description = "한국어 질문", example = "무료로 쓸 수 있나요?")
            @NotBlank(message = "{violation.faq.question.required}")
            @Size(max = 200, message = "{violation.faq.question.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.faq.question.pattern}")
            String question,
            @Schema(description = "영어 질문", example = "Is it free?")
            @NotBlank(message = "{violation.faq.question.required}")
            @Size(max = 200, message = "{violation.faq.question.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.faq.question.pattern}")
            String questionEn,
            @Schema(description = "일본어 질문. 비우면 한국어로 보인다", example = "無料で使えますか？")
            @Size(max = 200, message = "{violation.faq.question.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.faq.question.pattern}")
            String questionJa,
            @Schema(description = "중국어 질문. 비우면 한국어로 보인다", example = "可以免费使用吗？")
            @Size(max = 200, message = "{violation.faq.question.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.faq.question.pattern}")
            String questionZh,
            @Schema(description = "한국어 답변. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "네, 가입과 기본 기능은 무료입니다.")
            @NotBlank(message = "{violation.faq.answer.required}")
            @Size(max = 2000, message = "{violation.faq.answer.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.faq.answer.pattern}")
            String answer,
            @Schema(description = "영어 답변. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "Yes, signing up and the basic features are free.")
            @NotBlank(message = "{violation.faq.answer.required}")
            @Size(max = 2000, message = "{violation.faq.answer.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.faq.answer.pattern}")
            String answerEn,
            @Schema(description = "일본어 답변. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "はい、登録と基本機能は無料です。")
            @Size(max = 2000, message = "{violation.faq.answer.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.faq.answer.pattern}")
            String answerJa,
            @Schema(description = "중국어 답변. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "是的，注册和基本功能免费。")
            @Size(max = 2000, message = "{violation.faq.answer.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.faq.answer.pattern}")
            String answerZh,
            @Schema(description = "순서 (0~9999, 작은 수가 먼저)", example = "1")
            @NotNull(message = "{violation.code.sortOrder.required}")
            @Min(value = 0, message = "{violation.code.sortOrder.range}")
            @Max(value = 9999, message = "{violation.code.sortOrder.range}")
            Integer sortOrder
    ) {
        public SaveRequest {
            questionJa = AdminDisplayDto.blankToNull(questionJa);
            questionZh = AdminDisplayDto.blankToNull(questionZh);
            answer = AdminDisplayDto.text(answer);
            answerEn = AdminDisplayDto.text(answerEn);
            answerJa = AdminDisplayDto.text(answerJa);
            answerZh = AdminDisplayDto.text(answerZh);
        }
    }

    @Schema(name = "FaqVisibilityRequest", description = "FAQ 숨김·공개")
    public record VisibilityRequest(
            @Schema(description = "true 면 공개, false 면 숨김", example = "true")
            @NotNull(message = "{violation.code.visible.required}")
            Boolean visible
    ) {
    }

    @Schema(name = "FaqListRequest", description = "화면용 FAQ 조건")
    public record ListRequest(
            @Schema(description = "사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_WEB", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "분류 (SERVICE: 서비스 소개, ACCOUNT: 가입·계정, MATCHING: 매칭, SAFETY: 안전·신고, OTHER: 기타). 비우면 전체", example = "SERVICE")
            FaqCategoryCode category
    ) {
    }

    @Schema(name = "FaqSearchRequest", description = "관리자 FAQ 목록 조건")
    public record SearchRequest(
            @Schema(description = "노출할 사이트", example = "NOVA_WEB")
            DisplaySiteCode site,
            @Schema(description = "분류", example = "SERVICE")
            FaqCategoryCode category,
            @Schema(description = "공개 여부. 비우면 모두", example = "true")
            Boolean visible,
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

        public SearchQuery toQuery() {
            return new SearchQuery(site, category, visible);
        }
    }

    /** 목록 조건. null 은 조건 없음 */
    public record SearchQuery(DisplaySiteCode site, FaqCategoryCode category, Boolean visible) {
    }

    @Schema(name = "AdminFaqResponse", description = "관리자용 FAQ")
    public record AdminFaqResponse(
            @Schema(description = "번호", example = "1") Long faqId,
            @Schema(description = "노출할 사이트", example = "NOVA_WEB") DisplaySiteCode site,
            @Schema(description = "노출할 사이트 이름", example = "Nova 광고 사이트") String siteName,
            @Schema(description = "분류", example = "SERVICE") FaqCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 질문") String question,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 질문") String questionEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 질문") String questionJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 질문") String questionZh,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 답변") String answer,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 답변") String answerEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 답변") String answerJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 답변") String answerZh,
            @Schema(description = "순서 (작은 수가 먼저)", example = "1") Integer sortOrder,
            @Schema(description = "공개 여부", example = "true") boolean visible
    ) {
        public static AdminFaqResponse of(FaqEntity faq) {
            return new AdminFaqResponse(faq.getId(), faq.getSite(), faq.getSite().getDesc(), faq.getCategory(),
                    faq.getQuestion(), faq.getQuestionEn(), faq.getQuestionJa(), faq.getQuestionZh(),
                    faq.getAnswer(), faq.getAnswerEn(), faq.getAnswerJa(), faq.getAnswerZh(),
                    faq.getSortOrder(), faq.isVisible());
        }
    }

    @Schema(name = "FaqItem", description = "화면용 FAQ 하나. 글자는 HTML 이 아닌 일반 글자이므로 글자로만 보여 준다")
    public record FaqItem(
            @Schema(description = "번호", example = "1") Long faqId,
            @Schema(description = "분류 (SERVICE: 서비스 소개, ACCOUNT: 가입·계정, MATCHING: 매칭, SAFETY: 안전·신고, OTHER: 기타)", example = "SERVICE") FaqCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "질문", example = "무료로 쓸 수 있나요?") String question,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "답변. 줄바꿈이 들어 있을 수 있다", example = "네, 가입과 기본 기능은 무료입니다.") String answer
    ) {
        public static FaqItem of(FaqEntity faq, String lang) {
            return new FaqItem(faq.getId(), faq.getCategory(), faq.questionIn(lang), faq.answerIn(lang));
        }
    }
}
