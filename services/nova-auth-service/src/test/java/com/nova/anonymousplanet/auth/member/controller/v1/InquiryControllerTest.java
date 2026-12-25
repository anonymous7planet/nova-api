package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.InquiryFileService;
import com.nova.anonymousplanet.auth.member.service.InquiryService;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.web.configuration.converter.StringToEnumConverterFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : InquiryControllerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 문의 API 의 입력 검사 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class InquiryControllerTest {

    private final InquiryService service = mock(InquiryService.class);
    private final InquiryFileService fileService = mock(InquiryFileService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        DefaultFormattingConversionService conversion = new DefaultFormattingConversionService();
        conversion.addConverterFactory(new StringToEnumConverterFactory());
        mockMvc = MockMvcBuilders.standaloneSetup(new InquiryController(service), new AdminInquiryController(service, fileService))
                .setControllerAdvice(new RestExceptionHandler())
                .setConversionService(conversion)
                .build();
    }

    @ParameterizedTest
    @CsvSource({"ERROR,100,2000,200", "ERROR,101,1,400", "ERROR,1,2001,400", "ERROR,0,1,400", "ERROR,1,0,400", "NOPE,1,1,400", ",1,1,400"})
    @DisplayName("문의하기: 종류·제목(100자)·내용(2000자)은 필수")
    void create(String category, int title, int content, int expected) throws Exception {
        var request = multipart("/v1/inquiries").param("title", "가".repeat(title)).param("content", "가".repeat(content));
        if (category != null) {
            request.param("category", category);
        }
        mockMvc.perform(request).andExpect(status().is(expected));
    }

    @Test
    @DisplayName("관리자 목록: 조건을 보내지 않으면 첫 페이지 20개다")
    void list() throws Exception {
        when(service.getInquiries(any())).thenReturn(NovaPagingResponse.empty(0, 20));
        mockMvc.perform(get("/v1/admin/inquiries")).andExpect(status().isOk());
        verify(service).getInquiries(new InquiryDto.SearchRequest(null, null, null, null, 0, 20));
    }

    @ParameterizedTest
    @ValueSource(strings = {"status=NOPE", "category=NOPE", "from=20261201", "page=-1", "size=101"})
    @DisplayName("관리자 목록: 잘못된 조건은 400")
    void invalidList(String query) throws Exception {
        mockMvc.perform(get("/v1/admin/inquiries?" + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @CsvSource({"2000,200", "2001,400", "0,400"})
    @DisplayName("답변은 필수이고 2000자까지다")
    void answer(int length, int expected) throws Exception {
        mockMvc.perform(post("/v1/admin/inquiries/1/answer").contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":{\"answer\":\"" + "가".repeat(length) + "\"}}")).andExpect(status().is(expected));
    }

    @Test
    @DisplayName("첨부 파일은 브라우저가 실행하지 않고 내려받게 하고, 브라우저에 남기지 않는다")
    void file() throws Exception {
        when(fileService.load(1L, 2L)).thenReturn(new ReportDto.FileContent("a.txt", "application/octet-stream", new byte[]{1}));
        mockMvc.perform(get("/v1/admin/inquiries/1/files/2")).andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")));
    }
}
