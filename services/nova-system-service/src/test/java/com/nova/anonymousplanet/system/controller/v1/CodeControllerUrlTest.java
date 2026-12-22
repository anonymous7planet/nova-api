package com.nova.anonymousplanet.system.controller.v1;

import com.nova.anonymousplanet.system.service.CodeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 공통 코드 API 주소 (/v1/codes/...) */
class CodeControllerUrlTest {

    private final CodeService codeService = mock(CodeService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new CodeController(codeService)).build();

    @Test
    @DisplayName("새 주소 /v1/codes/enums, /enums/{enumName}, /groups/{groupCode} 로 조회한다")
    void newUrls() throws Exception {
        when(codeService.getAllSystemCodes()).thenReturn(Map.of());
        when(codeService.getCodeTree(anyString(), anyString())).thenReturn(List.of());

        mockMvc.perform(get("/v1/codes/enums")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/codes/enums/gender")).andExpect(status().isOk());
        mockMvc.perform(get("/v1/codes/groups/HOBBY").header("Accept-Language", "en")).andExpect(status().isOk());

        verify(codeService).getSpecificSystemCode("gender");
        verify(codeService).getCodeTree("HOBBY", "en");
    }

    @Test
    @DisplayName("코드 종류 이름은 50자, 그룹 코드는 20자를 넘으면 400 이다")
    void pathLength() throws Exception {
        mockMvc.perform(get("/v1/codes/enums/" + "e".repeat(51))).andExpect(status().isBadRequest());
        mockMvc.perform(get("/v1/codes/groups/" + "G".repeat(21))).andExpect(status().isBadRequest());

        verifyNoInteractions(codeService);
    }

    @Test
    @DisplayName("예전 주소 /v1/code/public/... 는 더 이상 없다 (404)")
    void oldUrlsRemoved() throws Exception {
        mockMvc.perform(get("/v1/code/public/system")).andExpect(status().isNotFound());
        mockMvc.perform(get("/v1/code/public/group/HOBBY")).andExpect(status().isNotFound());
    }
}
