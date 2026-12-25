package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.service.MemberMemoService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMemberMemoControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 회원 운영 메모 API 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMemberMemoControllerTest {

    private static final String URL = "/v1/admin/members/member/memos";

    private final MemberMemoService service = mock(MemberMemoService.class);
    private final UserInfo manager = new UserInfo(9L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminMemberMemoController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    @BeforeEach
    void setUp() {
        UserContext.setUserInfo(manager);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    private void write(String content, int status) throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"body\":{\"content\":\"" + content + "\"}}"))
                .andExpect(status().is(status));
    }

    @Test
    @DisplayName("목록은 보내지 않으면 첫 페이지 20개이고, 삭제는 회원과 메모 번호를 함께 넘긴다")
    void listAndDelete() throws Exception {
        when(service.getMemos(manager, "member", 0, 20)).thenReturn(NovaPagingResponse.empty(0, 20));

        mockMvc.perform(get(URL)).andExpect(status().isOk());
        verify(service).getMemos(manager, "member", 0, 20);
        mockMvc.perform(delete(URL + "/7")).andExpect(status().isOk());
        verify(service).delete(manager, "member", 7L);
    }

    @Test
    @DisplayName("쓰기: 앞뒤 빈칸을 떼고, 500자까지 받는다")
    void create() throws Exception {
        write("  안내함  ", 200);
        verify(service).create(manager, "member", "안내함");
        write("가".repeat(500), 200);
        verify(service).create(manager, "member", "가".repeat(500));
    }

    @Test
    @DisplayName("쓰기: 비었거나 501자면 400")
    void invalidContent() throws Exception {
        write("   ", 400);
        write("가".repeat(501), 400);
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101"})
    @DisplayName("목록: 잘못된 페이지는 400")
    void invalidPage(String query) throws Exception {
        mockMvc.perform(get(URL + "?" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
