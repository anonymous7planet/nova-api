package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.service.SurveyQuestionService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSurveyQuestionController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항 관리 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 맞선 설문 문항")
@RestController
@RequestMapping("/v1/admin/survey-questions")
@RequiredArgsConstructor
public class AdminSurveyQuestionController {

    private final SurveyQuestionService surveyQuestionService;

    @Operation(summary = "설문 문항 목록 조회", description = "숨긴 것까지 회원에게 묻는 순서대로 돌려준다. 조건은 모두 선택이다. 매니저 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_LIST", name = "설문 문항 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<SurveyQuestionDto.QuestionResponse>>> getQuestions(
            @ParameterObject @ModelAttribute @Valid SurveyQuestionDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.getQuestions(request)));
    }

    @Operation(summary = "설문 문항 상세 조회", description = "없는 번호면 404(AUTH-404-12). 매니저 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_VIEW", name = "설문 문항 상세 조회")
    @GetMapping("/{questionId}")
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> getQuestion(
            @Parameter(description = "문항 번호", example = "1") @PathVariable Long questionId) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.getQuestion(questionId)));
    }

    @Operation(summary = "설문 문항 등록", description = "숨긴 상태로 맨 뒤에 등록된다. 보기는 2~4개이고 같은 보기가 있으면 400(AUTH-400-22). 관리자 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_CREATE", name = "설문 문항 등록")
    @PostMapping
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> create(
            @RequestBody @Valid NovaRequest<SurveyQuestionDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "설문 문항 수정", description = "순서, 공개 여부, 매칭 설정만 빼고 통째로 바꾼다. 답변한 회원이 있으면 409(AUTH-409-22)이므로 숨기고 새로 등록한다. 없는 번호면 404(AUTH-404-12). 관리자 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_UPDATE", name = "설문 문항 수정")
    @PutMapping("/{questionId}")
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> update(
            @Parameter(description = "문항 번호", example = "1") @PathVariable Long questionId,
            @RequestBody @Valid NovaRequest<SurveyQuestionDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.update(UserContext.getUserInfo(), questionId, request.body())));
    }

    @Operation(summary = "설문 문항 순서 변경", description = "작은 수를 먼저 묻는다. 새 문항은 10씩 띄워 등록되므로 사이의 수를 넣으면 그 자리로 간다. 없는 번호면 404(AUTH-404-12). 관리자 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_ORDER_CHANGE", name = "설문 문항 순서 변경")
    @PutMapping("/{questionId}/order")
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> changeOrder(
            @Parameter(description = "문항 번호", example = "1") @PathVariable Long questionId,
            @RequestBody @Valid NovaRequest<SurveyQuestionDto.OrderRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.changeOrder(UserContext.getUserInfo(), questionId, request.body().sortOrder())));
    }

    @Operation(summary = "설문 문항 매칭 설정 변경", description = "소개 점수에 반영할 중요도와 비교 방법을 정한다. 답변한 회원이 있어도 바꿀 수 있고, 다음 소개부터 반영된다. 없는 번호면 404(AUTH-404-12). 관리자 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_MATCHING_CHANGE", name = "설문 문항 매칭 설정 변경")
    @PutMapping("/{questionId}/matching")
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> changeMatching(
            @Parameter(description = "문항 번호", example = "1") @PathVariable Long questionId,
            @RequestBody @Valid NovaRequest<SurveyQuestionDto.MatchingRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.changeMatching(UserContext.getUserInfo(), questionId, request.body())));
    }

    @Operation(summary = "설문 문항 숨김·공개", description = "공개한 문항만 회원에게 묻는다. 없는 번호면 404(AUTH-404-12). 관리자 이상.")
    @AdminActivity(code = "SURVEY_QUESTION_VISIBILITY_CHANGE", name = "설문 문항 숨김·공개")
    @PutMapping("/{questionId}/visibility")
    public ResponseEntity<NovaResponse<SurveyQuestionDto.QuestionResponse>> changeVisibility(
            @Parameter(description = "문항 번호", example = "1") @PathVariable Long questionId,
            @RequestBody @Valid NovaRequest<SurveyQuestionDto.VisibilityRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyQuestionService.changeVisibility(UserContext.getUserInfo(), questionId, request.body().visible())));
    }
}
