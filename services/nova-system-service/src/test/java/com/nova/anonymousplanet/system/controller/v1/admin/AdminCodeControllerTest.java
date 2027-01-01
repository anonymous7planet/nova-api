package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import org.junit.jupiter.api.AfterEach;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.system.controller.v1.CodeController;
import com.nova.anonymousplanet.system.handler.RestExceptionHandler;
import com.nova.anonymousplanet.system.service.AdminCodeService;
import com.nova.anonymousplanet.system.service.CodeService;
import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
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
 * fileName : AdminCodeControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공통 코드 관리 API 의 주소·입력 검증·활동 기록 이름, 공개 조회의 언어
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminCodeControllerTest {

    private static final String VALID = "{\"codeId\":\"REGION_SEOUL\",\"groupCode\":\"REGION\",\"name\":\"서울\",\"nameEn\":\"Seoul\",\"sortOrder\":0}";

    private final AdminCodeService service = mock(AdminCodeService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminCodeController(service)).setControllerAdvice(new RestExceptionHandler()).build();

    private void send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body, int status) throws Exception {
        mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("조회·추가·수정·숨김 주소가 서비스로 이어진다")
    void urls() throws Exception {
        login(UserRoleCode.SYSTEM);
        mockMvc.perform(get("/v1/admin/codes?groupCode=REGION")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/codes")).andExpect(status().isOk());
        send(post("/v1/admin/codes"), VALID, 200);
        send(put("/v1/admin/codes/REGION_SEOUL"), VALID, 200);
        send(put("/v1/admin/codes/REGION_SEOUL/visibility"), "{\"visible\":false}", 200);
        verify(service).getCodes("REGION");
        verify(service).getCodes(null);
        verify(service).create(any(), any());
        verify(service).update(any(), eq("REGION_SEOUL"), any());
        verify(service).changeVisibility(any(), eq("REGION_SEOUL"), eq(false));
    }

    @Test
    @DisplayName("조회는 최고관리자만: 관리자·매니저는 403")
    void viewSuperAdminOnly() throws Exception {
        for (UserRoleCode role : new UserRoleCode[]{UserRoleCode.ADMIN, UserRoleCode.MANAGER}) {
            login(role);
            mockMvc.perform(get("/v1/admin/codes")).andExpect(status().isForbidden());
        }
        verifyNoInteractions(service);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private static void login(UserRoleCode role) {
        UserContext.setUserInfo(new UserInfo(1L, "admin-uuid", role, UserStatusCode.NORMAL, "127.0.0.1"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "REGION_SEOUL|seoul", "REGION_SEOUL|1SEOUL", "REGION_SEOUL|A B", "REGION_SEOUL|ABCDEFGHIJKLMNOPQRSTU", "서울|''", "서울|줄\\n바꿈",
            "Seoul|''", "0|-1", "0|10000", "0|null"})
    @DisplayName("코드 모양·이름·순서가 잘못되면 400")
    void invalid(String from, String to) throws Exception {
        send(post("/v1/admin/codes"), VALID.replace(":" + from, ":" + to).replace("\"" + from + "\"", "\"" + to + "\""), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("이름은 50자까지, 표시 여부는 필수")
    void limits() throws Exception {
        send(post("/v1/admin/codes"), VALID.replace("서울", "가".repeat(51)), 400);
        send(put("/v1/admin/codes/A/visibility"), "{}", 400);
        verifyNoInteractions(service);
        send(post("/v1/admin/codes"), VALID.replace("서울", "가".repeat(50)), 200);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminCodeController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"en-US,en;q=0.9|en", "zh-CN|zh", "fr|ko", "ko-KR|ko"})
    @DisplayName("공개 조회: 지역이 붙은 언어도 지원 언어로 바꿔 찾는다")
    void publicLanguage(String header, String lang) throws Exception {
        CodeService codeService = mock(CodeService.class);
        MockMvcBuilders.standaloneSetup(new CodeController(codeService)).setLocaleResolver(new NovaLocaleAutoConfiguration().localeResolver()).build()
                .perform(get("/v1/codes/groups/REGION").header("Accept-Language", header)).andExpect(status().isOk());
        verify(codeService).getCodeTree("REGION", lang);
    }
}
