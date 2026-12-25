package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyDto;
import com.nova.anonymousplanet.auth.member.service.SurveyService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Locale;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : SurveyControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 API 의 주소와 요청 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SurveyControllerTest {

    private final SurveyService service = mock(SurveyService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SurveyController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void submit(String answers, int status) throws Exception {
        mockMvc.perform(post("/v1/surveys/today").contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":{\"answers\":" + answers + "}}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("주소 3개가 서비스로 이어지고, 요청한 언어가 넘어간다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/surveys/today").locale(Locale.JAPANESE)).andExpect(status().isOk());
        mockMvc.perform(get("/v1/surveys/answers").locale(Locale.ENGLISH)).andExpect(status().isOk());
        mockMvc.perform(get("/v1/surveys/answers?page=1&size=100").locale(Locale.KOREAN)).andExpect(status().isOk());
        submit("[{\"questionId\":7,\"choiceNo\":4}]", 200);
        verify(service).getToday(any(), eq("ja"));
        verify(service).getMyAnswers(any(), eq(0), eq(20), eq("en"));
        verify(service).getMyAnswers(any(), eq(1), eq(100), eq("ko"));
        verify(service).submit(any(), eq(new SurveyDto.SubmitRequest(List.of(new SurveyDto.Answer(7L, 4)))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "[]", "[null]", "[{\"questionId\":7}]", "[{\"choiceNo\":1}]", "[{\"questionId\":7,\"choiceNo\":0}]", "[{\"questionId\":7,\"choiceNo\":5}]",
            "[{\"questionId\":1,\"choiceNo\":1},{\"questionId\":2,\"choiceNo\":1},{\"questionId\":3,\"choiceNo\":1},{\"questionId\":4,\"choiceNo\":1}]"})
    @DisplayName("답변이 1~3개가 아니거나 값이 틀리면 400")
    void invalid(String answers) throws Exception {
        submit(answers, 400);
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=101"})
    @DisplayName("답변 목록의 페이지 값이 잘못되면 400")
    void invalidPage(String query) throws Exception {
        mockMvc.perform(get("/v1/surveys/answers" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
