package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.dto.v1.ManualMatchingDto;
import com.nova.anonymousplanet.auth.member.service.ManualMatchingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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
 * fileName : AdminManualMatchingControllerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 수동 매칭 API 의 주소와 요청 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminManualMatchingControllerTest {

    private static final String PATH = "/v1/admin/manual-matchings";

    private final ManualMatchingService service = mock(ManualMatchingService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminManualMatchingController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void create(String user, String target, String reason, int status) throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":{\"userUuid\":\"" + user + "\",\"targetUserUuid\":\"" + target + "\",\"reason\":\"" + reason + "\"}}"))
                .andExpect(status().is(status));
    }

    @Test
    @DisplayName("목록은 보내지 않으면 첫 페이지 20개")
    void lists() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isOk());
        verify(service).getMatchings(any(), eq(0), eq(20));
        mockMvc.perform(get("/v1/admin/members/user-1/matching-candidates").param("page", "2").param("size", "100")).andExpect(status().isOk());
        verify(service).getCandidates(any(), eq("user-1"), eq(2), eq(100));
    }

    @Test
    @DisplayName("소개: 이유는 500자까지이고 앞뒤 빈칸을 뗀다")
    void create() throws Exception {
        create("a", "b", " " + "가".repeat(500) + " ", 200);
        verify(service).create(any(), eq(new ManualMatchingDto.CreateRequest("a", "b", "가".repeat(500))));
    }

    @Test
    @DisplayName("회원이나 이유가 없거나 너무 길면 400")
    void invalid() throws Exception {
        create("", "b", "이유", 400);
        create("a", "", "이유", 400);
        create("a", "b", "  ", 400);
        create("a", "b", "가".repeat(501), 400);
        create("a".repeat(41), "b", "이유", 400);
        mockMvc.perform(get(PATH).param("size", "101")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
