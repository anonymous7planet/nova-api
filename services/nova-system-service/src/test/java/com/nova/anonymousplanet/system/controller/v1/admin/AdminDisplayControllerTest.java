package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.controller.v1.DisplayController;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.handler.RestExceptionHandler;
import com.nova.anonymousplanet.system.service.AdminDisplayService;
import com.nova.anonymousplanet.system.service.DisplayService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1.admin
 * fileName : AdminDisplayControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너 API 의 주소·입력 검증·활동 기록 이름, 화면용 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminDisplayControllerTest {

    private static final String VALID = """
            {"site":"NOVA_APP","shape":"CENTER_POPUP","audience":"ALL","title":"제목","titleEn":"Title","content":"본문","contentEn":"Content",
            "buttonText":"보기","buttonTextEn":"See","linkUrl":"/notices","startAt":"2026-12-24T10:00:00","endAt":"2026-12-25T10:00:00","sortOrder":0}""";

    private final AdminDisplayService service = mock(AdminDisplayService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminDisplayController(service)).setControllerAdvice(new RestExceptionHandler()).build();

    private void send(MockHttpServletRequestBuilder request, String body, int status) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("목록·상세·등록·수정·끄기 주소가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/admin/displays?site=NOVA_APP&shape=TOP_BANNER&status=ACTIVE&page=1&size=10")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/displays")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/displays/7")).andExpect(status().isOk());
        send(post("/v1/admin/displays"), VALID, 200);
        send(put("/v1/admin/displays/7"), VALID, 200);
        send(put("/v1/admin/displays/7/visibility"), "{\"visible\":true}", 200);
        verify(service).getDisplays(new AdminDisplayDto.SearchQuery(DisplaySiteCode.NOVA_APP, DisplayShapeCode.TOP_BANNER, DisplayStatusCode.ACTIVE, null), 1, 10);
        verify(service).getDisplays(new AdminDisplayDto.SearchQuery(null, null, null, null), 0, 20);
        verify(service).getDisplay(7L);
        verify(service).create(any(), any());
        verify(service).update(any(), eq(7L), any());
        verify(service).changeVisibility(any(), eq(7L), eq(true));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/notices?a=1&b=2#top", "https://example.com/event?a=1&b=2"})
    @DisplayName("링크: 사이트 안의 주소와 https 주소는 된다")
    void validLinks(String link) throws Exception {
        send(post("/v1/admin/displays"), VALID.replace("/notices", link), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"//evil.com", "/\\\\evil.com", "/a\\nb", "http://example.com", "javascript:alert(1)", "JAVASCRIPT:alert(1)", "data:text/html,a",
            "https://", " https://example.com", "https://a.com/a b", "notices", "https:\\\\evil.com"})
    @DisplayName("링크: 다른 사이트로 새거나 스크립트가 되는 주소는 400")
    void invalidLinks(String link) throws Exception {
        send(post("/v1/admin/displays"), VALID.replace("/notices", link), 400);
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"\"NOVA_APP\"|null", "\"NOVA_APP\"|\"NONE\"", "\"CENTER_POPUP\"|null", "\"ALL\"|null", "\"제목\"|\" \"", "\"Title\"|null",
            "\"제목\"|\"줄\\n바꿈\"", "\"본문\"|\"탭\\t문자\"", "\"보기\"|\"줄\\n바꿈\"", "\"2026-12-24T10:00:00\"|null", "\"2026-12-25T10:00:00\"|null", ":0}|:-1}", ":0}|:10000}"})
    @DisplayName("필수 값이 없거나 모양이 틀리면 400")
    void invalid(String from, String to) throws Exception {
        assertThat(VALID).contains(from);
        send(post("/v1/admin/displays"), VALID.replace(from, to), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("길이: 제목 100자, 본문 1000자(줄바꿈 포함), 버튼 30자까지")
    void limits() throws Exception {
        send(post("/v1/admin/displays"), VALID.replace("제목", "가".repeat(101)), 400);
        send(post("/v1/admin/displays"), VALID.replace("본문", "가".repeat(1001)), 400);
        send(post("/v1/admin/displays"), VALID.replace("보기", "가".repeat(31)), 400);
        send(put("/v1/admin/displays/7/visibility"), "{}", 400);
        verifyNoInteractions(service);
        send(post("/v1/admin/displays"), VALID.replace("제목", "가".repeat(100)).replace("본문", "가".repeat(998) + "\\r\\n나").replace("보기", "가".repeat(30)), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=0", "?size=101", "?status=NONE", "/abc"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String query) throws Exception {
        mockMvc.perform(get("/v1/admin/displays" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminDisplayController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }

    @Test
    @DisplayName("화면용 조회: 사이트는 필수, 로그인 여부를 안 보내면 로그인 전으로 본다")
    void publicDisplays() throws Exception {
        DisplayService displayService = mock(DisplayService.class);
        MockMvc publicMvc = MockMvcBuilders.standaloneSetup(new DisplayController(displayService, org.mockito.Mockito.mock(com.nova.anonymousplanet.system.storage.DisplayImageStorage.class)))
                .setControllerAdvice(new RestExceptionHandler()).setLocaleResolver(new NovaLocaleAutoConfiguration().localeResolver()).build();
        publicMvc.perform(get("/v1/displays")).andExpect(status().isBadRequest());
        publicMvc.perform(get("/v1/displays?site=NOVA_APP").header("Accept-Language", "en-US")).andExpect(status().isOk());
        publicMvc.perform(get("/v1/displays?site=NOVA_APP&loggedIn=true").header("Accept-Language", "ko")).andExpect(status().isOk());
        verify(displayService).getActive(DisplaySiteCode.NOVA_APP, false, "en");
        verify(displayService).getActive(DisplaySiteCode.NOVA_APP, true, "ko");
    }

    @Test
    @DisplayName("이미지 주소: 있으면 그 형식으로 오래 캐시하게 주고, 없으면 404")
    void image() throws Exception {
        var storage = org.mockito.Mockito.mock(com.nova.anonymousplanet.system.storage.DisplayImageStorage.class);
        org.mockito.Mockito.when(storage.load("a.png")).thenReturn(java.util.Optional.of(new byte[]{1}));
        MockMvc publicMvc = MockMvcBuilders.standaloneSetup(new DisplayController(mock(com.nova.anonymousplanet.system.service.DisplayService.class), storage)).build();

        publicMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v1/displays/images/a.png"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("image/png"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Cache-Control", "max-age=2592000, public"));
        publicMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/v1/displays/images/b.png"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound());
    }

    @Test
    @DisplayName("이미지 올리기: multipart PUT 을 받는다")
    void upload() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart(org.springframework.http.HttpMethod.PUT, "/v1/admin/displays/1/images/ko")
                        .file(new org.springframework.mock.web.MockMultipartFile("file", "a.png", "image/png", new byte[]{1})))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        org.mockito.Mockito.verify(service).uploadImage(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq("ko"), org.mockito.ArgumentMatchers.any());
    }
}
