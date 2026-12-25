package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.service.MatchingWeightService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMatchingWeightControllerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 API 의 주소와 요청 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMatchingWeightControllerTest {

    private static final String PATH = "/v1/admin/matching-weights";

    private final MatchingWeightService service = mock(MatchingWeightService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AdminMatchingWeightController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .build();

    @Test
    @DisplayName("조회와 변경. 0과 100도 보낼 수 있다")
    void getAndPut() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isOk());
        verify(service).getWeight();
        mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"body\": {\"hobby\": 100, \"age\": 0, \"region\": 0, \"lifestyle\": 0}}"))
                .andExpect(status().isOk());
        verify(service).updateWeight(any(), eq(new MatchingWeightDto.UpdateRequest(100, 0, 0, 0)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"hobby\": 101, \"age\": 0, \"region\": 0, \"lifestyle\": 0", "\"hobby\": 101, \"age\": -1, \"region\": 0, \"lifestyle\": 0",
            "\"hobby\": 60, \"age\": 20, \"region\": 20"})
    @DisplayName("0~100을 벗어나거나 빠진 비율이 있으면 400")
    void invalid(String body) throws Exception {
        mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"body\": {" + body + "}}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
