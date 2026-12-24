package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.service.UserSanctionService;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSanctionControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 제재 API 의 주소와 입력값
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminSanctionControllerTest {

    private final UserSanctionService service = mock(UserSanctionService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminSanctionController(service), new UserSanctionController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void send(String url, String body, int status) throws Exception {
        mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("목록·취소·영구 정지 결정·내 제재 주소가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/admin/sanctions?userUuid=u&type=PERMANENT_REVIEW&page=1&size=100")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/members/me/sanctions")).andExpect(status().isOk());
        send("/v1/admin/sanctions/7/cancel", "{\"reason\":\"" + "가".repeat(200) + "\"}", 200);
        send("/v1/admin/sanctions/7/permanent", "{\"permanent\":false,\"reason\":\"기간 정지로 충분\"}", 200);
        verify(service).getSanctions("u", SanctionTypeCode.PERMANENT_REVIEW, 1, 100);
        verify(service).cancel(any(), eq(7L), any());
        verify(service).decidePermanent(any(), eq(7L), eq(false));
    }

    @Test
    @DisplayName("사유가 없거나 200자를 넘거나, 결정 값이 없으면 400")
    void invalid() throws Exception {
        send("/v1/admin/sanctions/7/cancel", "{\"reason\":\" \"}", 400);
        send("/v1/admin/sanctions/7/cancel", "{\"reason\":\"" + "가".repeat(201) + "\"}", 400);
        send("/v1/admin/sanctions/7/permanent", "{\"reason\":\"사유\"}", 400);
        mockMvc.perform(get("/v1/admin/sanctions?type=NONE")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminSanctionController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
