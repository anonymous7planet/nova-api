package com.nova.anonymousplanet.member.dto.v1;

import jakarta.validation.constraints.AssertTrue;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nova.anonymousplanet.member.constant.SurveyTypeCode;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : SurveyDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문의 요청·응답 (회원용)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SurveyDto() {

    @Schema(name = "SurveyTodayResponse", description = "오늘의 설문")
    public record TodayResponse(
            @Schema(description = "오늘 설문을 제출했는지", example = "false") boolean submitted,
            @Schema(description = "다음 설문이 열리는 일시", example = "2026-12-26 13:00:00") LocalDateTime nextOpensAt,
            @Schema(description = "오늘의 질문. 제출했거나 물을 질문이 없으면 빈 목록") List<QuestionItem> questions
    ) {
    }

    @Schema(name = "SurveyQuestionItem", description = "질문과 보기. 요청한 언어로 나가고, 없으면 한국어다")
    public record QuestionItem(
            @Schema(description = "문항 번호", example = "1") Long questionId,
            @Schema(description = "분류", example = "LEISURE") SurveyCategoryCode category,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "질문", example = "주말은 어떻게 보내고 싶나요?") String question,
            @Schema(description = "문항 유형 (CHOICE: 객관식, TEXT: 주관식)", example = "CHOICE") SurveyTypeCode type,
            @Schema(description = "보기. 주관식은 빈 목록") List<ChoiceItem> choices,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용(설명 글). 없으면 null", example = "내가 생각하는 쉬는 날을 알려 주세요.") String content
    ) {
        public static QuestionItem of(SurveyQuestionEntity question, String lang) {
            List<SurveyQuestionDto.Choice> choices = question.getChoices();
            return new QuestionItem(question.getId(), question.getCategory(), question.questionIn(lang), question.getType(),
                    IntStream.range(0, choices.size()).mapToObj(i -> new ChoiceItem(i + 1, choices.get(i).textIn(lang))).toList(),
                    question.contentIn(lang));
        }
    }

    @Schema(name = "SurveyChoiceItem", description = "보기")
    public record ChoiceItem(
            @Schema(description = "보기 번호 (1부터)", example = "1") int choiceNo,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "보기", example = "집에서 쉬기") String text
    ) {
    }

    @Schema(name = "SurveySubmitRequest", description = "오늘의 설문 제출. 오늘의 질문에 모두 답해야 한다")
    public record SubmitRequest(
            @Schema(description = "답변 1~3개")
            @NotNull(message = "{violation.survey.answers.size}")
            @Size(min = 1, max = 3, message = "{violation.survey.answers.size}")
            List<@NotNull(message = "{violation.survey.answer.required}") @Valid Answer> answers
    ) {
    }

    @Schema(name = "SurveyAnswerRequest", description = "질문 하나의 답. 객관식은 choiceNo, 주관식은 text 중 하나만 보낸다")
    public record Answer(
            @Schema(description = "문항 번호", example = "1")
            @NotNull(message = "{violation.survey.answer.required}")
            Long questionId,
            @Schema(description = "객관식: 고른 보기 번호 (1~4)", example = "2")
            @Min(value = 1, message = "{violation.survey.answer.required}")
            @Max(value = 4, message = "{violation.survey.answer.required}")
            Integer choiceNo,
            @Schema(description = "주관식: 답 (최대 200자)", example = "바닷가에서 산책하기")
            @Size(max = 200, message = "{violation.survey.text.size}")
            String text
    ) {
        public Answer {
            text = text == null || text.isBlank() ? null : text.trim();
        }

        @JsonIgnore
        @Schema(hidden = true)
        @AssertTrue(message = "{violation.survey.answer.required}")
        public boolean isAnswered() {
            return (choiceNo == null) != (text == null);
        }
    }

    @Schema(name = "MySurveyAnswerListRequest", description = "내 설문 답변 목록 조건")
    public record MyAnswersRequest(
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public MyAnswersRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "MySurveyAnswer", description = "내가 답한 질문")
    public record MyAnswer(
            @Schema(description = "질문과 보기") QuestionItem question,
            @Schema(description = "내가 고른 보기 번호. 주관식이면 null", example = "2") Integer choiceNo,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내가 쓴 주관식 답. 객관식이면 null") String text,
            @Schema(description = "설문 날짜. 한국 시간 13시에 바뀐다", example = "2026-12-25") LocalDate surveyDate
    ) {
        public static MyAnswer of(SurveyAnswerRepository.Row row, String lang) {
            return new MyAnswer(QuestionItem.of(row.question(), lang), row.answer().getChoiceNo(), row.answer().getAnswerText(), row.answer().getSurveyDate());
        }
    }
}
