package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.exception.user.ProfileImageCountException;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.service.ProfileImageService;
import com.nova.anonymousplanet.core.util.JsonUtils;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.resolver.NovaUserArgumentResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : ProfileImageControllerTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 API 테스트 (multipart 받기, 로그인 회원, 사진 보기 응답)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class ProfileImageControllerTest {

    private final ProfileImageService service = mock(ProfileImageService.class);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ProfileImageController(service))
            .setControllerAdvice(new RestExceptionHandler())
            .setCustomArgumentResolvers(new NovaUserArgumentResolver())
            .setMessageConverters(new ByteArrayHttpMessageConverter(), new JacksonJsonHttpMessageConverter((JsonMapper) JsonUtils.getMapper()))
            .build();

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    private static void loginAs(long userId) {
        UserContext.setUserInfo(new UserInfo(userId, "uuid-" + userId, null, null, "127.0.0.1"));
    }

    @Test
    @DisplayName("PUT /v1/members/me/profile-images: multipart files 를 순서대로 로그인한 회원 것으로 넘긴다")
    @SuppressWarnings("unchecked")
    void replace() throws Exception {
        loginAs(7L);
        when(service.replace(eq(7L), any(), any())).thenReturn(List.of());

        mockMvc.perform(multipart("/v1/members/me/profile-images")
                        .file(new MockMultipartFile("files", "a.jpg", "image/jpeg", new byte[]{1}))
                        .file(new MockMultipartFile("files", "b.jpg", "image/jpeg", new byte[]{2}))
                        .file(new MockMultipartFile("files", "c.png", "image/png", new byte[]{3}))
                        .param("idPhotoOrder", "2")
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isOk());

        ArgumentCaptor<List<MultipartFile>> files = ArgumentCaptor.forClass(List.class);
        verify(service).replace(eq(7L), files.capture(), eq(2));
        assertThat(files.getValue()).extracting(MultipartFile::getOriginalFilename).containsExactly("a.jpg", "b.jpg", "c.png");
    }

    @Test
    @DisplayName("files 항목이 없으면 서비스에 null 로 넘겨 개수 오류(AUTH-400-08)로 처리한다")
    void missingFiles() throws Exception {
        loginAs(7L);
        when(service.replace(7L, null, null)).thenThrow(new ProfileImageCountException());

        mockMvc.perform(multipart("/v1/members/me/profile-images")
                        .file(new MockMultipartFile("other", "a.jpg", "image/jpeg", new byte[]{1}))
                        .with(request -> {
                            request.setMethod("PUT");
                            return request;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("AUTH-400-08"));
    }

    @Test
    @DisplayName("PUT /v1/members/me/profile-images/{imageId}/id-photo: 로그인한 회원의 사진을 증명사진으로 정한다")
    void chooseIdPhoto() throws Exception {
        loginAs(7L);
        when(service.chooseIdPhoto(7L, 12L)).thenReturn(List.of());
        mockMvc.perform(put("/v1/members/me/profile-images/12/id-photo")).andExpect(status().isOk());
        verify(service).chooseIdPhoto(7L, 12L);
    }

    @Test
    @DisplayName("GET /v1/members/me/profile-images: 로그인한 회원의 목록을 준다")
    void list() throws Exception {
        loginAs(9L);
        when(service.list(9L)).thenReturn(List.of());

        mockMvc.perform(get("/v1/members/me/profile-images")).andExpect(status().isOk());

        verify(service).list(9L);
    }

    @Test
    @DisplayName("사진 보기는 JPEG 파일 그대로, 하루 동안 브라우저에만 저장(private)하도록 응답한다")
    void view() throws Exception {
        when(service.load("u-1", "f.jpg")).thenReturn(new byte[]{(byte) 0xFF, (byte) 0xD8, 1});

        mockMvc.perform(get("/v1/members/u-1/profile-images/f.jpg"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(new byte[]{(byte) 0xFF, (byte) 0xD8, 1}))
                .andExpect(header().string("Cache-Control", "max-age=86400, private"));
    }

    @Test
    @DisplayName("사진 보기 경로 값이 너무 길면 400이다")
    void viewPathTooLong() throws Exception {
        mockMvc.perform(get("/v1/members/" + "u".repeat(41) + "/profile-images/f.jpg"))
                .andExpect(status().isBadRequest());
        verify(service, never()).load(any(), any());
    }
}
