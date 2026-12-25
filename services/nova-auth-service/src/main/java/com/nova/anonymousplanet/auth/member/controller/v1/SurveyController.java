package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SurveyDto;
import com.nova.anonymousplanet.auth.member.service.SurveyService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : SurveyController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 API (회원용)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "맞선 설문", description = "맞선 회원에게 매일 13시부터 질문을 조금씩 한다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/surveys")
@RequiredArgsConstructor
public class SurveyController {

    private final SurveyService surveyService;

    @Operation(summary = "오늘의 설문",
            description = "questions 가 비어 있지 않을 때만 설문을 띄운다. 답한 질문은 1년 동안 다시 나오지 않고, 그 뒤에는 새 질문이 모자란 날에만 다시 나온다. 맞선 회원이 아니면 403(AUTH-403-10).")
    @GetMapping("/today")
    public ResponseEntity<NovaResponse<SurveyDto.TodayResponse>> getToday(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(surveyService.getToday(userId, lang())));
    }

    @Operation(summary = "오늘의 설문 제출",
            description = "오늘의 질문에 모두 답해야 하고, 낸 뒤에는 고칠 수 없다. 이미 냈으면 409(AUTH-409-21), "
                    + "그사이 질문이 바뀌었으면 409(AUTH-409-23)이므로 다시 조회한다. 맞선 회원이 아니면 403(AUTH-403-10).")
    @PostMapping("/today")
    public ResponseEntity<NovaResponse<SurveyDto.TodayResponse>> submit(
            @Parameter(hidden = true) @CurrentUserId Long userId, @RequestBody @Valid NovaRequest<SurveyDto.SubmitRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(surveyService.submit(userId, request.body())));
    }

    @Operation(summary = "내 설문 답변", description = "최근에 답한 것부터 나온다. 다시 답한 질문은 새 답만 나온다. 나만 볼 수 있다.")
    @GetMapping("/answers")
    public ResponseEntity<NovaResponse<NovaPagingResponse<SurveyDto.MyAnswer>>> getMyAnswers(
            @Parameter(hidden = true) @CurrentUserId Long userId, @ParameterObject @ModelAttribute @Valid SurveyDto.MyAnswersRequest request) {
        return ResponseEntity.ok(NovaResponse.success(surveyService.getMyAnswers(userId, request.page(), request.size(), lang())));
    }

    private static String lang() {
        return LocaleContextHolder.getLocale().getLanguage();
    }
}
