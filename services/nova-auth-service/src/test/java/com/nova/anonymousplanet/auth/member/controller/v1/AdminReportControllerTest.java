package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportFileService;
import com.nova.anonymousplanet.auth.member.service.UserReportMessageService;
import com.nova.anonymousplanet.auth.member.service.UserReportService;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
    private final UserReportFileService files = mock(UserReportFileService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminReportController(service, files, mock(UserReportMessageService.class)), new UserReportController(service))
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
        send("/v1/admin/reports/7/handle", "{\"accepted\":false,\"memo\":\"" + "가".repeat(1000) + "\"}", 200);
        send("/v1/admin/reports/7/confirm", "{\"approved\":true,\"memo\":\"확인\"}", 200);
        verify(service).getReports(new ReportDto.SearchQuery(null, null, null), 0, 20);
        verify(service).getReports(new ReportDto.SearchQuery(ReportStatusCode.RECEIVED, ReportReasonCode.SPAM, "u"), 1, 100);
        verify(service).getReport(7L);
        verify(service).handle(any(), eq(7L), any());
        verify(service).confirm(any(), eq(7L), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?page=-1", "?size=101", "?status=NONE", "?reasonCode=NONE", "?reportedUserUuid=12345678901234567890123456789012345678901", "/abc"})
    @DisplayName("조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String query) throws Exception {
        mockMvc.perform(get("/v1/admin/reports" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("1차·2차: 결과와 의견(1000자 이하)이 필요하고, 점수는 1~3점이다")
    void invalidHandle() throws Exception {
        for (String body : new String[]{"{\"memo\":\"확인\"}", "{\"accepted\":true}", "{\"accepted\":true,\"memo\":\" \"}", "{\"accepted\":true,\"memo\":\"" + "가".repeat(1001) + "\"}",
                "{\"accepted\":true,\"memo\":\"확인\",\"points\":0}", "{\"accepted\":true,\"memo\":\"확인\",\"points\":4}", "{\"accepted\":true,\"memo\":\"확인\",\"violationCode\":\"NONE\"}"}) {
            send("/v1/admin/reports/7/handle", body, 400);
        }
        send("/v1/admin/reports/7/confirm", "{\"memo\":\"확인\"}", 400);
        send("/v1/admin/reports/7/confirm", "{\"approved\":true,\"memo\":\" \"}", 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("신고: multipart 로 받고, 상대와 사유가 필요하며 내용은 1000자까지")
    void report() throws Exception {
        MockMultipartFile file = new MockMultipartFile("files", "a.txt", "text/plain", new byte[]{1});
        mockMvc.perform(multipart("/v1/reports").file(file).file(file).param("reportedUserUuid", "u").param("reasonCode", "SPAM").param("description", " 내용 "))
                .andExpect(status().isOk());
        verify(service).report(any(), argThat(request -> request.reportedUserUuid().equals("u") && request.reasonCode() == ReportReasonCode.SPAM
                && request.description().equals("내용")), argThat(list -> list.size() == 2));
        mockMvc.perform(multipart("/v1/reports").file(file).param("reportedUserUuid", "one").param("reasonCode", "SPAM")).andExpect(status().isOk());
        verify(service).report(any(), argThat(request -> request.reportedUserUuid().equals("one")), argThat(list -> list.size() == 1));

        mockMvc.perform(multipart("/v1/reports").file(file).param("reasonCode", "SPAM")).andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/v1/reports").file(file).param("reportedUserUuid", "u")).andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/v1/reports").file(file).param("reportedUserUuid", "u").param("reasonCode", "NONE")).andExpect(status().isBadRequest());
        mockMvc.perform(multipart("/v1/reports").file(file).param("reportedUserUuid", "u").param("reasonCode", "SPAM").param("description", "가".repeat(1001)))
                .andExpect(status().isBadRequest());
        verifyNoMoreInteractions(service);
    }

    @Test
    @DisplayName("증거 파일은 원래 이름으로 내려받게 하고, 브라우저가 형식을 추측하거나 저장하지 않게 한다")
    void file() throws Exception {
        when(files.load(7L, 3L)).thenReturn(new ReportDto.FileContent("대화.png", "image/png", new byte[]{1, 2}));
        mockMvc.perform(get("/v1/admin/reports/7/files/3")).andExpect(status().isOk())
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(new byte[]{1, 2}))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "no-store"));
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
