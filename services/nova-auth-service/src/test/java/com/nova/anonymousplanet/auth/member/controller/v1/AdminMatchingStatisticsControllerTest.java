package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.service.MatchingStatisticsService;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMatchingStatisticsControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매칭 통계 API 의 주소와 기간 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMatchingStatisticsControllerTest {

    private static final String PATH = "/v1/admin/statistics/matching";

    private final MatchingStatisticsService service = mock(MatchingStatisticsService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminMatchingStatisticsController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @Test
    @DisplayName("기간을 보내지 않으면 30일이고, 7·90일도 고를 수 있다")
    void days() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isOk());
        mockMvc.perform(get(PATH + "/daily")).andExpect(status().isOk());
        verify(service).getSummary(30);
        verify(service).getDaily(30);
        mockMvc.perform(get(PATH + "/weights")).andExpect(status().isOk());
        verify(service).getByWeight(30);
        mockMvc.perform(get(PATH + "?days=7")).andExpect(status().isOk());
        mockMvc.perform(get(PATH + "/daily?days=90")).andExpect(status().isOk());
        verify(service).getSummary(7);
        verify(service).getDaily(90);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "8", "-7", "abc"})
    @DisplayName("7·30·90이 아닌 기간은 400")
    void invalidDays(String days) throws Exception {
        mockMvc.perform(get(PATH).param("days", days)).andExpect(status().isBadRequest());
        mockMvc.perform(get(PATH + "/daily").param("days", days)).andExpect(status().isBadRequest());
        mockMvc.perform(get(PATH + "/weights").param("days", days)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
