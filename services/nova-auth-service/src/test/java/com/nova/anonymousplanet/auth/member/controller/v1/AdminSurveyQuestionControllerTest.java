package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.service.SurveyQuestionService;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSurveyQuestionControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 설문 문항 API 의 주소·입력 검증·활동 기록 이름
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminSurveyQuestionControllerTest {

    private static final String URL = "/v1/admin/survey-questions";
    private static final String VALID = """
            {"category":"LEISURE","question":"질문","questionEn":"Question","choices":[{"text":"집","textEn":"Home"},{"text":"산","textEn":"Mountain"}]}""";

    private final SurveyQuestionService service = mock(SurveyQuestionService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSurveyQuestionController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void send(MockHttpServletRequestBuilder request, String body, int status) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    private static String choices(int count) {
        return VALID.substring(0, VALID.indexOf('[')) + "[" + String.join(",", java.util.Collections.nCopies(count, "{\"text\":\"집\",\"textEn\":\"Home\"}")) + "]}";
    }

    @Test
    @DisplayName("주소 7개가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isOk());
        mockMvc.perform(get(URL + "?category=MONEY&visible=false&page=1&size=100")).andExpect(status().isOk());
        mockMvc.perform(get(URL + "/7")).andExpect(status().isOk());
        send(post(URL), VALID, 200);
        send(put(URL + "/7"), VALID, 200);
        send(put(URL + "/7/order"), "{\"sortOrder\":15}", 200);
        send(put(URL + "/7/matching"), "{\"importance\":3,\"compare\":\"CLOSE\"}", 200);
        send(put(URL + "/7/visibility"), "{\"visible\":true}", 200);
        verify(service).getQuestions(new SurveyQuestionDto.SearchRequest(null, null, 0, 20));
        verify(service).getQuestions(new SurveyQuestionDto.SearchRequest(SurveyCategoryCode.MONEY, false, 1, 100));
        verify(service).getQuestion(7L);
        verify(service).create(any(), any());
        verify(service).update(any(), eq(7L), any());
        verify(service).changeOrder(any(), eq(7L), eq(15));
        verify(service).changeMatching(any(), eq(7L), eq(new SurveyQuestionDto.MatchingRequest(3, SurveyCompareCode.CLOSE)));
        verify(service).changeVisibility(any(), eq(7L), eq(true));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"\"LEISURE\"|null", "\"LEISURE\"|\"NONE\"", "\"질문\"|\" \"", "\"Question\"|null", "\"질문\"|\"줄\\n바꿈\"",
            "\"집\"|\" \"", "\"Home\"|null", "\"산\"|\"탭\\t문자\"", "{\"text\":\"집\",\"textEn\":\"Home\"}|null"})
    @DisplayName("필수 값이 없거나 모양이 틀리면 400")
    void invalid(String from, String to) throws Exception {
        assertThat(VALID).contains(from);
        send(post(URL), VALID.replace(from, to), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("한도: 보기 2~4개, 질문 200자, 보기 50자, 순서 0~999999")
    void limits() throws Exception {
        send(post(URL), choices(1), 400);
        send(post(URL), choices(5), 400);
        send(post(URL), VALID.replace("질문", "가".repeat(201)), 400);
        send(post(URL), VALID.replace("집", "가".repeat(51)), 400);
        for (String order : new String[]{"-1", "1000000", "null"}) {
            send(put(URL + "/7/order"), "{\"sortOrder\":" + order + "}", 400);
        }
        send(put(URL + "/7/visibility"), "{}", 400);
        for (String matching : new String[]{"{\"compare\":\"SAME\"}", "{\"importance\":0,\"compare\":\"SAME\"}", "{\"importance\":4,\"compare\":\"SAME\"}",
                "{\"importance\":1}", "{\"importance\":1,\"compare\":\"NONE\"}"}) {
            send(put(URL + "/7/matching"), matching, 400);
        }
        verifyNoInteractions(service);
        send(post(URL), choices(4), 200);
        send(post(URL), VALID.replace("질문", "가".repeat(200)).replace("집", "가".repeat(50)), 200);
        send(put(URL + "/7/order"), "{\"sortOrder\":0}", 200);
        send(put(URL + "/7/order"), "{\"sortOrder\":999999}", 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"?category=NONE", "?visible=maybe", "?page=-1", "?size=101", "/abc"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String query) throws Exception {
        mockMvc.perform(get(URL + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminSurveyQuestionController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
