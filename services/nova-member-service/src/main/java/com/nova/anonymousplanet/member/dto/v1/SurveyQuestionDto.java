package com.nova.anonymousplanet.member.dto.v1;

import jakarta.validation.constraints.AssertTrue;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nova.anonymousplanet.member.constant.SurveyTypeCode;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : SurveyQuestionDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항 관리의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SurveyQuestionDto() {

    /** 줄바꿈 같은 특수 문자는 받지 않는다 */
    private static final String LINE_PATTERN = "\\P{Cntrl}*";

    @Schema(name = "SurveyChoice", description = "보기. 번호는 목록에서의 차례(1부터)다")
    public record Choice(
            @Schema(description = "한국어 보기 (최대 50자)", example = "집에서 쉬기")
            @NotBlank(message = "{violation.survey.choice.required}")
            @Size(max = 50, message = "{violation.survey.choice.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String text,
            @Schema(description = "영어 보기 (최대 50자)", example = "Resting at home")
            @NotBlank(message = "{violation.survey.choice.required}")
            @Size(max = 50, message = "{violation.survey.choice.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String textEn,
            @Schema(description = "일본어 보기 (최대 50자). 비우면 한국어로 보인다", example = "家で休む")
            @Size(max = 50, message = "{violation.survey.choice.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String textJa,
            @Schema(description = "중국어 보기 (최대 50자). 비우면 한국어로 보인다", example = "在家休息")
            @Size(max = 50, message = "{violation.survey.choice.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String textZh
    ) {
        public Choice {
            text = trim(text);
            textEn = trim(textEn);
            textJa = trim(textJa);
            textZh = trim(textZh);
        }

        /** 이 언어의 보기. 없으면 한국어 */
        public String textIn(String lang) {
            return inLanguage(lang, text, textEn, textJa, textZh);
        }
    }

    @Schema(name = "SurveyQuestionSaveRequest", description = "문항 등록·수정. 수정은 순서와 공개 여부만 빼고 통째로 바꾼다")
    public record SaveRequest(
            @Schema(description = "분류 (MARRIAGE: 결혼관, DATING: 연애, MONEY: 돈, FAMILY: 가족과 자녀, CONFLICT: 갈등과 대화, LIFESTYLE: 생활 습관, LEISURE: 여가와 취미, WORK: 일과 목표, PERSONALITY: 성격과 마음, LIFE: 살고 싶은 삶)", example = "LEISURE")
            @NotNull(message = "{violation.survey.category.required}")
            SurveyCategoryCode category,
            @Schema(description = "한국어 질문 (최대 200자)", example = "주말은 어떻게 보내고 싶나요?")
            @NotBlank(message = "{violation.survey.question.required}")
            @Size(max = 200, message = "{violation.survey.question.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String question,
            @Schema(description = "영어 질문 (최대 200자)", example = "How do you like to spend weekends?")
            @NotBlank(message = "{violation.survey.question.required}")
            @Size(max = 200, message = "{violation.survey.question.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String questionEn,
            @Schema(description = "일본어 질문 (최대 200자). 비우면 한국어로 보인다", example = "週末はどう過ごしたいですか？")
            @Size(max = 200, message = "{violation.survey.question.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String questionJa,
            @Schema(description = "중국어 질문 (최대 200자). 비우면 한국어로 보인다", example = "你想怎样度过周末？")
            @Size(max = 200, message = "{violation.survey.question.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String questionZh,
            @Schema(description = "객관식은 보기 2~4개를 보여 줄 순서대로. 주관식은 비운다")
            @Size(max = 4, message = "{violation.survey.choices.size}")
            List<@NotNull(message = "{violation.survey.choice.required}") @Valid Choice> choices,
            @Schema(description = "문항 유형 (CHOICE: 객관식, TEXT: 주관식). 비우면 객관식", example = "CHOICE")
            SurveyTypeCode type,
            @Schema(description = "한국어 내용(설명 글, 최대 200자)", example = "내가 생각하는 쉬는 날을 알려 주세요.")
            @Size(max = 200, message = "{violation.survey.content.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String content,
            @Schema(description = "영어 내용(설명 글, 최대 200자)", example = "Tell us about your ideal day off.")
            @Size(max = 200, message = "{violation.survey.content.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String contentEn,
            @Schema(description = "일본어 내용(설명 글, 최대 200자)", example = "理想の休日を教えてください。")
            @Size(max = 200, message = "{violation.survey.content.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String contentJa,
            @Schema(description = "중국어 내용(설명 글, 최대 200자)", example = "请说说你理想的休息日。")
            @Size(max = 200, message = "{violation.survey.content.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.survey.line.pattern}")
            @JsonSerialize(using = PlainTextSerializer.class)
            String contentZh
    ) {
        public SaveRequest {
            question = trim(question);
            questionEn = trim(questionEn);
            questionJa = trim(questionJa);
            questionZh = trim(questionZh);
            content = trim(content);
            contentEn = trim(contentEn);
            contentJa = trim(contentJa);
            contentZh = trim(contentZh);
            choices = choices == null ? List.of() : choices;
            type = type == null ? SurveyTypeCode.CHOICE : type;
        }

        @JsonIgnore
        @Schema(hidden = true)
        @AssertTrue(message = "{violation.survey.choices.size}")
        public boolean isChoicesValid() {
            return type == SurveyTypeCode.TEXT ? choices.isEmpty() : choices.size() >= 2;
        }
    }

    @Schema(name = "SurveyQuestionOrderRequest", description = "문항 순서 변경")
    public record OrderRequest(
            @Schema(description = "순서 (0~999999, 작은 수가 먼저). 같으면 먼저 등록한 것부터", example = "15")
            @NotNull(message = "{violation.survey.order.range}")
            @Min(value = 0, message = "{violation.survey.order.range}")
            @Max(value = 999999, message = "{violation.survey.order.range}")
            Integer sortOrder
    ) {
    }

    @Schema(name = "SurveyQuestionMatchingRequest", description = "문항을 소개 점수에 반영하는 방법")
    public record MatchingRequest(
            @Schema(description = "중요도 (1~3). 클수록 크게 반영한다", example = "3")
            @NotNull(message = "{violation.survey.importance.range}")
            @Min(value = 1, message = "{violation.survey.importance.range}")
            @Max(value = 3, message = "{violation.survey.importance.range}")
            Integer importance,
            @Schema(description = "비교 방법 (SAME: 같은 보기를 골라야 맞음, CLOSE: 가까운 보기일수록 맞음. 보기에 순서가 있는 문항에만 쓴다)", example = "SAME")
            @NotNull(message = "{violation.survey.compare.required}")
            SurveyCompareCode compare
    ) {
    }

    @Schema(name = "SurveyQuestionVisibilityRequest", description = "문항 숨김·공개")
    public record VisibilityRequest(
            @Schema(description = "true 면 공개, false 면 숨김", example = "true")
            @NotNull(message = "{violation.survey.visible.required}")
            Boolean visible
    ) {
    }

    @Schema(name = "SurveyQuestionSearchRequest", description = "문항 목록 조건. 모두 선택이다")
    public record SearchRequest(
            @Schema(description = "분류 (MARRIAGE: 결혼관, DATING: 연애, MONEY: 돈, FAMILY: 가족과 자녀, CONFLICT: 갈등과 대화, LIFESTYLE: 생활 습관, LEISURE: 여가와 취미, WORK: 일과 목표, PERSONALITY: 성격과 마음, LIFE: 살고 싶은 삶)", example = "LEISURE")
            SurveyCategoryCode category,
            @Schema(description = "공개 여부. 비우면 모두", example = "true")
            Boolean visible,
            @Schema(description = "문항 유형 (CHOICE: 객관식, TEXT: 주관식). 비우면 모두", example = "TEXT")
            SurveyTypeCode type,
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

        public YesNoCode visibleCode() {
            return visible == null ? null : visible ? YesNoCode.YES : YesNoCode.NO;
        }
    }

    @Schema(name = "SurveyQuestionResponse", description = "관리자용 설문 문항")
    public record QuestionResponse(
            @Schema(description = "문항 번호", example = "1") Long questionId,
            @Schema(description = "분류 (MARRIAGE: 결혼관, DATING: 연애, MONEY: 돈, FAMILY: 가족과 자녀, CONFLICT: 갈등과 대화, LIFESTYLE: 생활 습관, LEISURE: 여가와 취미, WORK: 일과 목표, PERSONALITY: 성격과 마음, LIFE: 살고 싶은 삶)", example = "LEISURE") SurveyCategoryCode category,
            @Schema(description = "분류 이름", example = "여가와 취미") String categoryName,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 질문", example = "주말은 어떻게 보내고 싶나요?") String question,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 질문", example = "How do you like to spend weekends?") String questionEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 질문", example = "週末はどう過ごしたいですか？") String questionJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 질문", example = "你想怎样度过周末？") String questionZh,
            @Schema(description = "문항 유형 (CHOICE: 객관식, TEXT: 주관식)", example = "CHOICE") SurveyTypeCode type,
            @Schema(description = "보기. 주관식은 빈 목록") List<Choice> choices,
            @Schema(description = "순서 (작은 수가 먼저)", example = "10") Integer sortOrder,
            @Schema(description = "중요도 (1~3)", example = "2") Integer importance,
            @Schema(description = "비교 방법 (SAME: 같은 보기를 골라야 맞음, CLOSE: 가까운 보기일수록 맞음)", example = "SAME") SurveyCompareCode compare,
            @Schema(description = "공개 여부", example = "true") boolean visible,
            @Schema(description = "답변한 회원이 있는지. 있으면 수정할 수 없다", example = "false") boolean answered,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "한국어 내용. 없으면 null") String content,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "영어 내용. 없으면 null") String contentEn,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "일본어 내용. 없으면 null") String contentJa,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "중국어 내용. 없으면 null") String contentZh
    ) {
        public static QuestionResponse of(SurveyQuestionEntity question, boolean answered) {
            return new QuestionResponse(question.getId(), question.getCategory(), question.getCategory().getDesc(), question.getQuestion(),
                    question.getQuestionEn(), question.getQuestionJa(), question.getQuestionZh(), question.getType(), question.getChoices(),
                    question.getSortOrder(), question.getImportance(), question.getCompare(), question.isVisible(), answered,
                    question.getContent(), question.getContentEn(), question.getContentJa(), question.getContentZh());
        }
    }

    public static String inLanguage(String lang, String ko, String en, String ja, String zh) {
        String value = switch (lang) {
            case "en" -> en;
            case "ja" -> ja;
            case "zh" -> zh;
            default -> ko;
        };
        return value == null ? ko : value;
    }

    /** 앞뒤 빈칸을 지운다. 빈칸뿐이면 비운 것으로 본다 */
    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
