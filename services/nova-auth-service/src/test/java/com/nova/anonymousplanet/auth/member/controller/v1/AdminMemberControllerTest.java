package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.MemberSortCode;
import com.nova.anonymousplanet.auth.member.constant.MemberTypeCode;
import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.service.AdminMemberService;
import com.nova.anonymousplanet.auth.service.UserSuspensionService;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.web.configuration.converter.StringToEnumConverterFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMemberControllerTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 관리 API 테스트 (조건 받기, 입력 검증, 정지·해제)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMemberControllerTest {

    private final AdminMemberService memberService = mock(AdminMemberService.class);
    private final UserSuspensionService suspensionService = mock(UserSuspensionService.class);
    private final com.nova.anonymousplanet.auth.member.service.UserSanctionService sanctionService = mock(com.nova.anonymousplanet.auth.member.service.UserSanctionService.class);
    private final UserInfo admin = new UserInfo(1L, "admin", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "127.0.0.1");
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        DefaultFormattingConversionService conversion = new DefaultFormattingConversionService();
        conversion.addConverterFactory(new StringToEnumConverterFactory());
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminMemberController(memberService, suspensionService, sanctionService))
                .setControllerAdvice(new RestExceptionHandler())
                .setConversionService(conversion)
                .build();
        UserContext.setUserInfo(admin);
    }

    @AfterEach
    void clear() {
        UserContext.clear();
    }

    @Test
    @DisplayName("목록: 조건을 코드 값으로 받고, 보내지 않으면 첫 페이지 20명이다")
    void list() throws Exception {
        when(memberService.getMembers(any(), any())).thenReturn(NovaPagingResponse.empty(0, 20));

        mockMvc.perform(get("/v1/admin/members")).andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(0));
        verify(memberService).getMembers(admin, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, MemberSortCode.JOINED, 0, 20));

        mockMvc.perform(get("/v1/admin/members").param("nickname", "별빛").param("status", "SUSPENDED").param("gender", "M")
                        .param("serviceMode", "DATE").param("memberType", "DATE").param("approval", "APPROVED").param("joinedFrom", "2026-12-01").param("joinedTo", "2026-12-31")
                        .param("minAge", "24").param("maxAge", "30").param("city", " 서울 ").param("reported", "true")
                        .param("lastLoginFrom", "2026-12-02").param("lastLoginTo", "2026-12-03").param("sort", "REPORT_COUNT")
                        .param("page", "1").param("size", "100"))
                .andExpect(status().isOk());
        verify(memberService).getMembers(admin, new AdminMemberDto.SearchRequest("별빛", UserStatusCode.SUSPENDED, GenderCode.MALE, ServiceModeCode.DATE, MemberTypeCode.DATE, SignupApprovalCode.APPROVED,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 24, 30, "서울", true, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3),
                MemberSortCode.REPORT_COUNT, 1, 100));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101", "nickname=123456789012345678901", "status=NOPE", "approval=NOPE", "memberType=NOPE", "joinedFrom=20261201",
            "minAge=-1", "maxAge=121", "reported=maybe", "lastLoginTo=20261201", "sort=nickname", "sort=PASSWORD"})
    @DisplayName("목록: 잘못된 조건은 400")
    void invalidList(String query) throws Exception {
        mockMvc.perform(get("/v1/admin/members?" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(memberService);
    }

    @Test
    @DisplayName("이메일·휴대폰 찾기는 본문으로 받고, 비어 있으면 400")
    void search() throws Exception {
        when(memberService.findByContact("user@example.com")).thenReturn(List.of());

        send("/v1/admin/members/search", "{\"contact\":\"user@example.com\"}", 200);
        send("/v1/admin/members/search", "{\"contact\":\" \"}", 400);
        verify(memberService).findByContact("user@example.com");
    }

    @Test
    @DisplayName("정지는 사유가 필수(200자까지)이고, 정지·해제에 로그인한 관리자를 넘긴다")
    void suspendAndResume() throws Exception {
        send("/v1/admin/members/member/suspend", "{\"reason\":\"" + "가".repeat(201) + "\"}", 400);
        send("/v1/admin/members/member/suspend", "{\"reason\":\"\"}", 400);
        verifyNoInteractions(suspensionService);

        send("/v1/admin/members/member/suspend", "{\"reason\":\"욕설 신고\"}", 200);
        mockMvc.perform(post("/v1/admin/members/member/resume")).andExpect(status().isOk());
        verify(suspensionService).suspend(admin, "member", "욕설 신고");
        verify(suspensionService).resume(admin, "member");
    }

    private void send(String path, String body, int expected) throws Exception {
        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"))
                .andExpect(status().is(expected));
    }
}
