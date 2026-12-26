package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.InvalidProfileImageException;
import com.nova.anonymousplanet.auth.exception.user.ProfileImageCountException;
import com.nova.anonymousplanet.auth.exception.user.ProfileImageNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.auth.member.image.ProfileImageProcessor;
import com.nova.anonymousplanet.auth.member.image.TestImages;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.storage.LocalFileStorage;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ProfileImageServiceTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 서비스 단위 테스트 (개수, 교체 시 파일 정리, 보기 경로 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class ProfileImageServiceTest {

    private static final String UUID = "11111111-2222-3333-4444-555555555555";

    @TempDir
    Path root;

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserProfileRepository profileRepository = mock(UserProfileRepository.class);
    private final UserProfileImageRepository imageRepository = mock(UserProfileImageRepository.class);
    private final UserEntity user = mock(UserEntity.class);
    private LocalFileStorage storage;
    private ProfileImageService service;

    @BeforeEach
    void setUp() {
        storage = new LocalFileStorage(root);
        service = new ProfileImageService(userRepository, profileRepository, imageRepository, new ProfileImageProcessor(1280, 0.8f), storage);
        when(user.getId()).thenReturn(7L);
        when(user.getUuid()).thenReturn(UUID);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(imageRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static List<MultipartFile> photos(int count) {
        List<MultipartFile> files = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            files.add(new MockMultipartFile("files", "p" + i + ".png", "image/png", TestImages.png(2000, 1000)));
        }
        return files;
    }

    private List<Path> storedFiles() throws Exception {
        Path dir = root.resolve(UUID);
        if (!Files.exists(dir)) {
            return List.of();
        }
        try (var files = Files.list(dir)) {
            return files.toList();
        }
    }

    @ParameterizedTest(name = "{0}장")
    @ValueSource(ints = {0, 2, 6})
    @DisplayName("소개팅/맞선을 켠 회원의 사진이 3장보다 적거나 5장보다 많으면 400이고 아무것도 저장하지 않는다")
    void rejectsWrongCount(int count) throws Exception {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.isDatingEnabled()).thenReturn(true);
        when(profileRepository.findById(7L)).thenReturn(Optional.of(profile));
        assertThatThrownBy(() -> service.replace(7L, photos(count))).isInstanceOf(ProfileImageCountException.class);

        assertThat(storedFiles()).isEmpty();
        verify(imageRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("친구찾기만 쓰는 회원은 1장부터 올릴 수 있다")
    void friendModeCount() {
        when(profileRepository.findById(7L)).thenReturn(Optional.of(mock(UserProfileEntity.class)));
        assertThat(service.replace(7L, photos(1))).hasSize(1);
        assertThatThrownBy(() -> service.replace(7L, photos(0))).isInstanceOf(ProfileImageCountException.class);
        assertThatThrownBy(() -> service.replace(7L, photos(6))).isInstanceOf(ProfileImageCountException.class);
    }

    @Test
    @DisplayName("3장을 올리면 압축해 저장하고, 첫 장이 대표·순서는 보낸 순서다")
    void storesCompressedImages() throws Exception {
        List<ProfileImageDto.ImageResponse> result = service.replace(7L, photos(3));

        assertThat(result).hasSize(3);
        assertThat(result).extracting(ProfileImageDto.ImageResponse::sortOrder).containsExactly(1, 2, 3);
        assertThat(result).extracting(ProfileImageDto.ImageResponse::isMain).containsExactly(YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        assertThat(result).allSatisfy(image ->
                assertThat(image.url()).matches("/api/auth/v1/members/" + UUID + "/profile-images/[0-9a-f-]{36}\\.jpg"));
        assertThat(storedFiles()).hasSize(3).allSatisfy(file -> {
            assertThat(file.getFileName().toString()).endsWith(".jpg");
            assertThat(Files.size(file)).isLessThan(400 * 1024);
        });
    }

    @Test
    @DisplayName("교체하면 예전 사진 기록을 지우고 예전 파일도 지운다")
    void replaceDeletesOldFiles() throws Exception {
        storage.save(UUID + "/old.jpg", new byte[]{1});
        UserProfileImageEntity old = UserProfileImageEntity.create(user, UUID + "/old.jpg", 1);
        when(imageRepository.findByUserIdOrderBySortOrderAsc(7L)).thenReturn(List.of(old));

        service.replace(7L, photos(5));

        verify(imageRepository).deleteAll(List.of(old));
        assertThat(storage.load(UUID + "/old.jpg")).isEmpty();
        assertThat(storedFiles()).hasSize(5);
    }

    @Test
    @DisplayName("한 장이라도 사진이 아니면 400이고, 파일도 기록도 남기지 않는다")
    void rejectsWhenOneIsInvalid() throws Exception {
        List<MultipartFile> files = photos(3);
        files.set(2, new MockMultipartFile("files", "a.txt", "text/plain", "hello".getBytes()));

        assertThatThrownBy(() -> service.replace(7L, files)).isInstanceOf(InvalidProfileImageException.class);

        assertThat(storedFiles()).isEmpty();
        verify(imageRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("DB 저장이 실패하면 새로 저장한 파일을 지운다")
    void cleansNewFilesWhenDbFails() throws Exception {
        when(imageRepository.saveAll(anyList())).thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.replace(7L, photos(3))).isInstanceOf(IllegalStateException.class);

        assertThat(storedFiles()).isEmpty();
    }

    @Test
    @DisplayName("로그인 정보(회원 ID)가 없으면 401 오류다")
    void requiresLogin() {
        assertThatThrownBy(() -> service.replace(null, photos(3))).isInstanceOf(NotFoundTokenException.class);
        assertThatThrownBy(() -> service.list(null)).isInstanceOf(NotFoundTokenException.class);
    }

    @Test
    @DisplayName("사진 보기는 서버가 만든 파일 이름(UUID.jpg)이고 지금 쓰는 사진일 때만 준다")
    void loadOnlyCurrentImages() {
        String file = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee.jpg";
        storage.save(UUID + "/" + file, new byte[]{9});
        when(imageRepository.existsByImageUrl(UUID + "/" + file)).thenReturn(true);

        assertThat(service.load(UUID, file)).containsExactly(9);

        for (String[] bad : new String[][]{{UUID, "../" + file}, {UUID, "a.jpg"}, {"..", file}, {UUID + "/x", file}}) {
            assertThatThrownBy(() -> service.load(bad[0], bad[1])).isInstanceOf(ProfileImageNotFoundException.class);
        }
        when(imageRepository.existsByImageUrl(UUID + "/" + file)).thenReturn(false);
        assertThatThrownBy(() -> service.load(UUID, file)).as("교체되어 지금 쓰지 않는 사진").isInstanceOf(ProfileImageNotFoundException.class);
    }
}
