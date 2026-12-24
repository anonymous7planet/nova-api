package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportService;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * fileName : AdminReportControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 신고 관리 API 의 주소·입력 검증·활동 기록 이름
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminReportControllerTest {

    private final UserReportService service = mock(UserReportService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminReportController(service), new UserReportController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void send(String url, String body, int status) throws Exception {
        mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("목록·상세·처리 주소가 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/admin/reports")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/reports?status=RECEIVED&reasonCode=SPAM&reportedUserUuid=u&page=1&size=100")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/admin/reports/7")).andExpect(status().isOk());
        send("/v1/admin/reports/7/handle", "{\"accepted\":false,\"memo\":\"" + "가".repeat(200) + "\"}", 200);
        verify(service).getReports(new ReportDto.SearchQuery(null, null, null), 0, 20);
        verify(service).getReports(new ReportDto.SearchQuery(ReportStatusCode.RECEIVED, ReportReasonCode.SPAM, "u"), 1, 100);
        verify(service).getReport(7L);
        verify(service).handle(any(), eq(7L), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=101", "?status=NONE", "?reasonCode=NONE", "?reportedUserUuid=12345678901234567890123456789012345678901", "/abc"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String query) throws Exception {
        mockMvc.perform(get("/v1/admin/reports" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("처리: 결과와 메모(200자 이하)가 필요하다")
    void invalidHandle() throws Exception {
        for (String body : new String[]{"{\"memo\":\"확인\"}", "{\"accepted\":true}", "{\"accepted\":true,\"memo\":\" \"}", "{\"accepted\":true,\"memo\":\"" + "가".repeat(201) + "\"}"}) {
            send("/v1/admin/reports/7/handle", body, 400);
        }
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("신고: 상대와 사유가 필요하고 내용은 1000자까지")
    void invalidReport() throws Exception {
        for (String body : new String[]{"{\"reasonCode\":\"SPAM\"}", "{\"reportedUserUuid\":\"u\"}", "{\"reportedUserUuid\":\"u\",\"reasonCode\":\"NONE\"}",
                "{\"reportedUserUuid\":\"u\",\"reasonCode\":\"SPAM\",\"description\":\"" + "가".repeat(1001) + "\"}"}) {
            send("/v1/reports", body, 400);
        }
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminReportController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
