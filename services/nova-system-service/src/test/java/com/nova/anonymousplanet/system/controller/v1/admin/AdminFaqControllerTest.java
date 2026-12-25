package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.controller.v1.FaqController;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.handler.RestExceptionHandler;
import com.nova.anonymousplanet.system.service.FaqService;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1.admin
 * fileName : AdminFaqControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : FAQ API 의 주소·입력 검증·활동 기록 이름, 화면용 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminFaqControllerTest {

    private static final String VALID = """
            {"site":"NOVA_WEB","category":"SERVICE","question":"질문","questionEn":"Question","answer":"답변","answerEn":"Answer","sortOrder":1}""";

    private final FaqService service = mock(FaqService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminFaqController(service), new FaqController(service))
            .setControllerAdvice(new RestExceptionHandler()).setLocaleResolver(new NovaLocaleAutoConfiguration().localeResolver()).build();

    private void send(MockHttpServletRequestBuilder request, String body, int status) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("관리자 주소 6개와 화면용 주소가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/admin/faqs?site=NOVA_WEB&category=SAFETY&visible=false&page=1&size=10")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/faqs/7")).andExpect(status().isOk());
        send(post("/v1/admin/faqs"), VALID, 200);
        send(put("/v1/admin/faqs/7"), VALID, 200);
        send(put("/v1/admin/faqs/7/visibility"), "{\"visible\":true}", 200);
        mockMvc.perform(delete("/v1/admin/faqs/7")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/faqs?site=NOVA_WEB").header("Accept-Language", "en-US")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/faqs?site=NOVA_WEB&category=ACCOUNT").header("Accept-Language", "ko")).andExpect(status().isOk());
        verify(service).searchForAdmin(new FaqDto.SearchQuery(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SAFETY, false), 1, 10);
        verify(service).getForAdmin(7L);
        verify(service).create(any(), any());
        verify(service).update(any(), eq(7L), any());
        verify(service).changeVisibility(any(), eq(7L), eq(true));
        verify(service).delete(any(), eq(7L));
        verify(service).getFaqs(DisplaySiteCode.NOVA_WEB, null, "en");
        verify(service).getFaqs(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.ACCOUNT, "ko");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"\"NOVA_WEB\"|null", "\"SERVICE\"|null", "\"SERVICE\"|\"NONE\"", "\"질문\"|\" \"", "\"Question\"|null", "\"답변\"|\" \"",
            "\"Answer\"|null", "\"질문\"|\"줄\\n바꿈\"", "\"답변\"|\"탭\\t문자\"", "1}|null}", "1}|-1}", "1}|10000}"})
    @DisplayName("필수 값이 없거나 모양이 틀리면 400")
    void invalid(String from, String to) throws Exception {
        assertThat(VALID).contains(from);
        send(post("/v1/admin/faqs"), VALID.replace(from, to), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("길이: 질문 200자, 답변 2000자까지")
    void limits() throws Exception {
        send(post("/v1/admin/faqs"), VALID.replace("질문", "가".repeat(201)), 400);
        send(post("/v1/admin/faqs"), VALID.replace("답변", "가".repeat(2001)), 400);
        send(put("/v1/admin/faqs/7/visibility"), "{}", 400);
        verifyNoInteractions(service);
        send(post("/v1/admin/faqs"), VALID.replace("질문", "가".repeat(200)).replace("답변", "가".repeat(2000)), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/faqs", "/v1/faqs?site=NONE", "/v1/faqs?site=NOVA_WEB&category=NONE", "/v1/admin/faqs?page=-1", "/v1/admin/faqs?size=101", "/v1/admin/faqs/abc"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminFaqController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
