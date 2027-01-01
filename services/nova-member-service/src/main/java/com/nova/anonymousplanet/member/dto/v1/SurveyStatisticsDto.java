package com.nova.anonymousplanet.member.dto.v1;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.nova.anonymousplanet.member.constant.SurveyTypeCode;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : SurveyStatisticsDto
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 관리자 설문 통계의 응답. 문항마다 어떤 보기를 많이 골랐는지 보여 준다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public record SurveyStatisticsDto() {

    @Schema(name = "SurveyQuestionStatisticsResponse", description = "문항 하나의 답변 분포")
    public record QuestionResponse(
            @Schema(description = "문항 번호", example = "1") Long questionId,
            @Schema(description = "분류", example = "LEISURE") SurveyCategoryCode category,
            @Schema(description = "분류 이름", example = "여가와 취미") String categoryName,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 질문", example = "주말은 어떻게 보내고 싶나요?") String question,
            @Schema(description = "공개 여부", example = "true") boolean visible,
            @Schema(description = "답변한 회원 수", example = "120") long answers,
            @Schema(description = "보기별 답변 수를 가렸는지. 답변한 회원이 5명보다 적으면 가린다", example = "false") boolean hidden,
            @Schema(description = "문항 유형 (CHOICE: 객관식, TEXT: 주관식)", example = "CHOICE") SurveyTypeCode type,
            @Schema(description = "보기. 주관식은 빈 목록이고 답은 주관식 답 조회로 본다") List<ChoiceResponse> choices
    ) {
    }

    @Schema(name = "SurveyChoiceStatisticsResponse", description = "보기 하나의 답변 수")
    public record ChoiceResponse(
            @Schema(description = "보기 번호 (1부터)", example = "1") int choiceNo,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 보기", example = "집에서 쉬기") String text,
            @Schema(description = "이 보기를 고른 회원 수. 가렸으면 null", example = "48") Long count,
            @Schema(description = "비율 (%). 가렸으면 null", example = "40.0") Double rate
    ) {
    }

    @Schema(name = "SurveyTextAnswerListRequest", description = "주관식 답 목록 조건")
    public record TextsRequest(
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}") Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}") @Max(value = 100, message = "{violation.pageSize.range}") Integer size
    ) {
        public TextsRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "SurveyTextAnswer", description = "주관식 답 하나. 누가 썼는지는 주지 않는다")
    public record TextResponse(
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "답") String text
    ) {
    }
}
