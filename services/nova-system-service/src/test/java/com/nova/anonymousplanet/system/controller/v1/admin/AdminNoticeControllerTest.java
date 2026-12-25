package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.controller.v1.NoticeController;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.handler.RestExceptionHandler;
import com.nova.anonymousplanet.system.service.NoticeService;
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
 * fileName : AdminNoticeControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항 API 의 주소·입력 검증·활동 기록 이름, 화면용 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminNoticeControllerTest {

    private static final String VALID = """
            {"site":"NOVA_APP","title":"제목","titleEn":"Title","content":"본문","contentEn":"Content","pinned":false,"publishAt":"2026-12-24T10:00:00"}""";

    private final NoticeService service = mock(NoticeService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminNoticeController(service), new NoticeController(service))
            .setControllerAdvice(new RestExceptionHandler()).setLocaleResolver(new NovaLocaleAutoConfiguration().localeResolver()).build();

    private void send(MockHttpServletRequestBuilder request, String body, int status) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("관리자 주소 6개와 화면용 주소 2개가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/admin/notices?site=NOVA_APP&status=SCHEDULED&page=1&size=10")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/notices/7")).andExpect(status().isOk());
        send(post("/v1/admin/notices"), VALID, 200);
        send(put("/v1/admin/notices/7"), VALID, 200);
        send(put("/v1/admin/notices/7/visibility"), "{\"visible\":true}", 200);
        mockMvc.perform(delete("/v1/admin/notices/7")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/notices?site=NOVA_APP").header("Accept-Language", "en-US")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/notices/7").header("Accept-Language", "ko")).andExpect(status().isOk());
        verify(service).searchForAdmin(new NoticeDto.SearchQuery(DisplaySiteCode.NOVA_APP, NoticeStatusCode.SCHEDULED), 1, 10);
        verify(service).getForAdmin(7L);
        verify(service).create(any(), any());
        verify(service).update(any(), eq(7L), any());
        verify(service).changeVisibility(any(), eq(7L), eq(true));
        verify(service).delete(any(), eq(7L));
        verify(service).getNotices(DisplaySiteCode.NOVA_APP, 0, 20, "en");
        verify(service).getNotice(7L, "ko");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"\"NOVA_APP\"|null", "\"제목\"|\" \"", "\"Title\"|null", "\"본문\"|\" \"", "\"Content\"|null", "\"제목\"|\"줄\\n바꿈\"",
            "\"본문\"|\"탭\\t문자\"", "false|null", "\"2026-12-24T10:00:00\"|null"})
    @DisplayName("필수 값이 없거나 모양이 틀리면 400")
    void invalid(String from, String to) throws Exception {
        assertThat(VALID).contains(from);
        send(post("/v1/admin/notices"), VALID.replace(from, to), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("길이: 제목 100자, 본문 5000자까지")
    void limits() throws Exception {
        send(post("/v1/admin/notices"), VALID.replace("제목", "가".repeat(101)), 400);
        send(post("/v1/admin/notices"), VALID.replace("본문", "가".repeat(5001)), 400);
        send(put("/v1/admin/notices/7/visibility"), "{}", 400);
        verifyNoInteractions(service);
        send(post("/v1/admin/notices"), VALID.replace("제목", "가".repeat(100)).replace("본문", "가".repeat(5000)), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/v1/notices", "/v1/notices?site=NONE", "/v1/notices?site=NOVA_APP&size=101", "/v1/notices/abc", "/v1/admin/notices?page=-1", "/v1/admin/notices?status=ENDED"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminNoticeController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
