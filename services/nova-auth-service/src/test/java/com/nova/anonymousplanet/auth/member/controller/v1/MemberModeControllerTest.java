package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberModeDto;
import com.nova.anonymousplanet.auth.member.service.MemberModeService;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : MemberModeControllerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 내 모드 주소와 요청 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberModeControllerTest {

    private final MemberModeService service = mock(MemberModeService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new MemberModeController(service))
            .setControllerAdvice(new RestExceptionHandler()).build();

    private void change(String mode, String body, int status) throws Exception {
        mockMvc.perform(put("/v1/members/me/modes/" + mode).contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}"))
                .andExpect(status().is(status));
    }

    @Test
    @DisplayName("조회와 변경이 서비스로 이어진다")
    void urls() throws Exception {
        mockMvc.perform(get("/v1/members/me/modes")).andExpect(status().isOk());
        change("DATING", "{\"enabled\":true,\"serviceMode\":\"MATCH\"}", 200);
        change("FRIEND", "{\"enabled\":false}", 200);
        verify(service).get(any());
        verify(service).change(any(), eq(MemberModeCode.DATING), eq(new MemberModeDto.ChangeRequest(true, ServiceModeCode.MATCH)));
        verify(service).change(any(), eq(MemberModeCode.FRIEND), eq(new MemberModeDto.ChangeRequest(false, null)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"NOPE | {\"enabled\":true}", "DATING | {}", "DATING | {\"enabled\":true,\"serviceMode\":\"FRIEND\"}"})
    @DisplayName("없는 모드, 빠진 값, 예전 소개팅 값이면 400")
    void invalid(String mode, String body) throws Exception {
        change(mode, body, 400);
        verifyNoInteractions(service);
    }
}
