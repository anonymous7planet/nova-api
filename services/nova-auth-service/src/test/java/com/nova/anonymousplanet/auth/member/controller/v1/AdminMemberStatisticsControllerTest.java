package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberStatisticsDto;
import com.nova.anonymousplanet.auth.member.service.MemberStatisticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 회원 통계 API: 응답 모양과 기간 검증 */
class AdminMemberStatisticsControllerTest {

    private final MemberStatisticsService service = mock(MemberStatisticsService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminMemberStatisticsController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @Test
    @DisplayName("회원 현황을 돌려준다")
    void members() throws Exception {
        when(service.getMembers()).thenReturn(new MemberStatisticsDto.MembersResponse(7, 5, 73, 1, 40,
                List.of(new MemberStatisticsDto.CountResponse("M", 32)), List.of(), List.of()));

        mockMvc.perform(get("/v1/admin/statistics/members")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todaySignups").value(7))
                .andExpect(jsonPath("$.data.genders[0].code").value("M"))
                .andExpect(jsonPath("$.data.genders[0].count").value(32));
    }

    @Test
    @DisplayName("기간을 보내지 않으면 30일이고, 7·90일도 고를 수 있다")
    void days() throws Exception {
        mockMvc.perform(get("/v1/admin/statistics/signups")).andExpect(status().isOk());
        verify(service).getDailySignups(30);
        for (int days : new int[]{7, 90}) {
            mockMvc.perform(get("/v1/admin/statistics/signups?days=" + days)).andExpect(status().isOk());
            verify(service).getDailySignups(days);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "8", "-7", "365", "abc", "7|30"})
    @DisplayName("7·30·90이 아닌 기간은 400")
    void invalidDays(String days) throws Exception {
        mockMvc.perform(get("/v1/admin/statistics/signups").param("days", days)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
