package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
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
            @Schema(description = "보기 2~4개. 보여 주는 순서대로") List<ChoiceResponse> choices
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
}
