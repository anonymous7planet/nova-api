package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.service.SurveyStatisticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSurveyStatisticsControllerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 설문 통계 API 의 주소와 조건 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminSurveyStatisticsControllerTest {

    private static final String PATH = "/v1/admin/statistics/surveys";

    private final SurveyStatisticsService service = mock(SurveyStatisticsService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSurveyStatisticsController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @Test
    @DisplayName("조건 없이도 조회되고, 분류와 공개 여부로 고를 수 있다")
    void search() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isOk());
        verify(service).getQuestions(new SurveyQuestionDto.SearchRequest(null, null, 0, 20));
        mockMvc.perform(get(PATH + "?category=MONEY&visible=true&page=1&size=5")).andExpect(status().isOk());
        verify(service).getQuestions(new SurveyQuestionDto.SearchRequest(SurveyCategoryCode.MONEY, true, 1, 5));
    }

    @ParameterizedTest
    @ValueSource(strings = {"category=NONE", "page=-1", "size=0", "size=101"})
    @DisplayName("없는 분류나 범위를 벗어난 페이지는 400")
    void invalid(String query) throws Exception {
        mockMvc.perform(get(PATH + "?" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
