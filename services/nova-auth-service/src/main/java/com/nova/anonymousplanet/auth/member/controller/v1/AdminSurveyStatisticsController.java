package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyStatisticsDto;
import com.nova.anonymousplanet.auth.member.service.SurveyStatisticsService;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSurveyStatisticsController
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 관리자 설문 통계 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 설문 통계", description = "맞선 설문의 문항별 답변 분포. 분석가를 포함한 모든 관리자가 볼 수 있다")
@RestController
@RequestMapping("/v1/admin/statistics/surveys")
@RequiredArgsConstructor
public class AdminSurveyStatisticsController {

    private final SurveyStatisticsService surveyStatisticsService;

    @Operation(summary = "설문 문항별 통계 조회",
            description = "문항마다 보기별 답변 수와 비율을 회원에게 묻는 순서대로 돌려준다. 답변한 회원이 5명보다 적으면 보기별 수를 가린다(hidden). 조건은 모두 선택이다.")
    @AdminActivity(code = "SURVEY_STATISTICS_VIEW", name = "설문 통계 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<SurveyStatisticsDto.QuestionResponse>>> getQuestions(
            @ParameterObject @ModelAttribute @Valid SurveyQuestionDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(surveyStatisticsService.getQuestions(request)));
    }
}
