package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.entity.UserReportFileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserReportFileRepository;
import com.nova.anonymousplanet.auth.storage.LocalFileStorage;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserReportFileServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 신고 첨부 파일의 검사·저장·읽기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class UserReportFileServiceTest {

    @TempDir
    Path root;

    private final UserReportFileRepository repository = mock(UserReportFileRepository.class);
    private UserReportFileService service;

    @BeforeEach
    void setUp() {
        service = new UserReportFileService(repository, new LocalFileStorage(root));
    }

    private static MultipartFile file(String name, String content) {
        return new MockMultipartFile("files", name, "image/png", content.getBytes(StandardCharsets.ISO_8859_1));
    }

    private void assertError(List<MultipartFile> files, AuthErrorCode expected) {
        assertThatThrownBy(() -> service.check(files)).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private long storedFiles() throws Exception {
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile).count();
        }
    }

    @Test
    @DisplayName("파일은 1~5개")
    void count() {
        assertError(null, AuthErrorCode.REPORT_FILE_COUNT);
        assertError(List.of(), AuthErrorCode.REPORT_FILE_COUNT);
        assertError(Collections.nCopies(6, file("a.txt", "x")), AuthErrorCode.REPORT_FILE_COUNT);
        assertThat(service.check(Collections.nCopies(5, file("a.txt", "x")))).hasSize(5);
    }

    @Test
    @DisplayName("이미지는 실제 내용으로 형식을 정하고, 나머지는 내려받기 전용이다")
    void contentType() {
        assertThat(service.check(List.of(file("a.JPG", "\u00FF\u00D8\u00FF\u00E0"), file("b.jpg", "\u0089PNG\r\n\u001a\n"), file("c.gif", "GIF89a.."),
                file("d.webp", "RIFF1234WEBPVP8 "), file("녹음.m4a", "data"))))
                .extracting(UserReportFileService.CheckedFile::contentType)
                .containsExactly("image/jpeg", "image/png", "image/gif", "image/webp", "application/octet-stream");
        assertThat(service.check(List.of(file("e.heic", "data"))).getFirst().contentType()).isEqualTo("application/octet-stream");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.exe", "a.html", "a.svg", "a.zip", "a.png.exe", "png", "", "a.png"})
    @DisplayName("허용하지 않는 확장자와, 이미지가 아닌데 이미지라고 한 파일은 400")
    void rejected(String name) {
        assertError(List.of(file(name, "<script>alert(1)</script>")), AuthErrorCode.REPORT_FILE_INVALID);
    }

    @Test
    @DisplayName("빈 파일은 400")
    void empty() {
        assertError(List.of(file("a.mp3", "")), AuthErrorCode.REPORT_FILE_INVALID);
    }

    @ParameterizedTest
    @CsvSource({"../../etc/a.txt, a.txt", "'C:\\Users\\me\\a.txt', a.txt", "대화 내용.png, 대화 내용.png"})
    @DisplayName("파일 이름에서 폴더 부분을 뺀다")
    void cleanName(String original, String expected) {
        assertThat(UserReportFileService.cleanName(original)).isEqualTo(expected);
    }

    @Test
    @DisplayName("긴 이름은 확장자를 남기고 200자로 줄이고, 줄바꿈과 글자 방향 문자는 뺀다")
    void longName() {
        assertThat(UserReportFileService.cleanName("가".repeat(300) + ".png")).hasSize(200).endsWith("가.png");
        assertThat(UserReportFileService.cleanName("a\r\n\u202Eb.txt")).isEqualTo("ab.txt");
    }

    @ParameterizedTest
    @CsvSource({"0, 2", "1, 0"})
    @DisplayName("신고 저장이 확정되면 파일이 남고, 취소되면 지워진다")
    void cleanup(int status, long expected) throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.save(7L, service.check(List.of(file("a.txt", "내용"), file("b.pdf", "x"))));
            assertThat(storedFiles()).isEqualTo(2);
            TransactionSynchronizationManager.getSynchronizations().forEach((TransactionSynchronization s) -> s.afterCompletion(status));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertThat(storedFiles()).isEqualTo(expected);
    }

    @Test
    @DisplayName("저장한 그대로 돌려주고, 다른 신고의 파일이거나 없으면 404")
    void load() {
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.save(7L, service.check(List.of(file("녹음.mp3", "sound"))));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        ArgumentCaptor<UserReportFileEntity> saved = ArgumentCaptor.forClass(UserReportFileEntity.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStorageKey()).matches("reports/7/[0-9a-f-]{36}\\.mp3");
        when(repository.findByIdAndReportId(1L, 7L)).thenReturn(Optional.of(saved.getValue()));
        assertThat(service.load(7L, 1L)).satisfies(file -> {
            assertThat(file.fileName()).isEqualTo("녹음.mp3");
            assertThat(file.content()).isEqualTo("sound".getBytes(StandardCharsets.UTF_8));
        });
        assertThatThrownBy(() -> service.load(8L, 1L)).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.REPORT_FILE_NOT_FOUND));
    }
}
