package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.dto.v1.GuestInquiryDto;
import com.nova.anonymousplanet.auth.member.service.GuestInquiryService;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
 * fileName : GuestInquiryControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의 API 의 주소·입력 검증·IP 전달·활동 기록 이름
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class GuestInquiryControllerTest {

    private static final String URL = "/v1/guest-inquiries";
    private static final String ADMIN_URL = "/v1/admin/guest-inquiries";
    private static final String VALID = """
            {"category":"SERVICE","name":"김노바","email":"guest@example.com","title":"제목","content":"내용","password":"pass12","privacyAgreedYn":"Y"}""";

    private final GuestInquiryService service = mock(GuestInquiryService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new GuestInquiryController(service), new AdminGuestInquiryController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void send(String url, String body, int status) throws Exception {
        mockMvc.perform(post(url).header("X-Client-IP", "1.2.3.4").contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"))
                .andExpect(status().is(status));
    }

    @Test
    @DisplayName("문의할 때 게이트웨이가 알려 준 IP를 넘기고, 나머지 주소도 서비스로 이어진다")
    void urls() throws Exception {
        send(URL, VALID, 200);
        verify(service).create("1.2.3.4", new GuestInquiryDto.CreateRequest(GuestInquiryCategoryCode.SERVICE, "김노바", "guest@example.com", "제목", "내용", "pass12", YesNoCode.YES));
        send(URL + "/lookup", "{\"inquiryNo\":\"7KQ2-M9XD-R4TA\",\"password\":\"pass12\"}", 200);
        verify(service).lookup(new GuestInquiryDto.LookupRequest("7KQ2-M9XD-R4TA", "pass12"));
        mockMvc.perform(get(ADMIN_URL)).andExpect(status().isOk());
        verify(service).getInquiries(new GuestInquiryDto.SearchRequest(null, null, null, null, 0, 20));
        mockMvc.perform(get(ADMIN_URL + "/7")).andExpect(status().isOk());
        verify(service).getInquiry(7L);
        send(ADMIN_URL + "/7/answer", "{\"answer\":\"답변\"}", 200);
        verify(service).answer(any(), eq(7L), eq("답변"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"\"SERVICE\"|null", "\"SERVICE\"|\"NONE\"", "\"김노바\"|\" \"", "guest@example.com|guest", "\"제목\"|\" \"", "\"내용\"|null",
            "pass12|pass1", "pass12|aaaaaaaaaaaaaaaaaaaaa", "\"Y\"|\"N\"", "\"Y\"|null"})
    @DisplayName("문의: 필수 값이 없거나 모양이 틀리거나 동의하지 않으면 400")
    void invalid(String from, String to) throws Exception {
        assertThat(VALID).contains(from);
        send(URL, VALID.replace(from, to), 400);
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("길이: 이름 50자, 제목 100자, 내용 2000자, 비밀번호 20자까지")
    void limits() throws Exception {
        send(URL, VALID.replace("김노바", "가".repeat(51)), 400);
        send(URL, VALID.replace("제목", "가".repeat(101)), 400);
        send(URL, VALID.replace("내용", "가".repeat(2001)), 400);
        send(ADMIN_URL + "/7/answer", "{\"answer\":\"" + "가".repeat(2001) + "\"}", 400);
        send(URL + "/lookup", "{\"inquiryNo\":\"" + "2".repeat(21) + "\",\"password\":\"pass12\"}", 400);
        send(URL + "/lookup", "{\"inquiryNo\":\"7KQ2-M9XD-R4TA\"}", 400);
        verifyNoInteractions(service);
        send(URL, VALID.replace("김노바", "가".repeat(50)).replace("제목", "가".repeat(100)).replace("내용", "가".repeat(2000)).replace("pass12", "a".repeat(20)), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"?status=NONE", "?category=ACCOUNT", "?from=2026", "?page=-1", "?size=101", "/abc"})
    @DisplayName("관리자 조회 조건이나 번호가 잘못되면 400")
    void invalidQuery(String query) throws Exception {
        mockMvc.perform(get(ADMIN_URL + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("모든 관리자 API 에 활동 기록 이름이 있다")
    void activityNames() {
        for (Method method : AdminGuestInquiryController.class.getDeclaredMethods()) {
            if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                assertThat(method.isAnnotationPresent(AdminActivity.class)).as(method.getName()).isTrue();
            }
        }
    }
}
