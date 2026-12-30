package com.nova.anonymousplanet.member.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.storage
 * fileName : LocalFileStorageTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 로컬 파일 저장소 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class LocalFileStorageTest {

    @TempDir
    Path root;

    @Test
    @DisplayName("키로 저장하고 읽고 지운다. 같은 키는 덮어쓰고, 임시 파일은 남지 않는다")
    void saveLoadDelete() throws Exception {
        LocalFileStorage storage = new LocalFileStorage(root);

        storage.save("user-1/a.jpg", new byte[]{1, 2});
        storage.save("user-1/a.jpg", new byte[]{3});

        assertThat(storage.load("user-1/a.jpg")).hasValueSatisfying(bytes -> assertThat(bytes).containsExactly(3));
        try (var files = Files.list(root.resolve("user-1"))) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("a.jpg");
        }

        storage.delete("user-1/a.jpg");
        storage.delete("user-1/a.jpg"); // 없어도 오류가 아니다
        assertThat(storage.load("user-1/a.jpg")).isEmpty();
    }

    @Test
    @DisplayName("저장 폴더 밖으로 나가는 키(../, 절대 경로, 빈 값)는 거부한다")
    void rejectsOutsideRoot() {
        LocalFileStorage storage = new LocalFileStorage(root.resolve("images"));

        for (String key : new String[]{"../secret.txt", "user/../../secret.txt", root.toAbsolutePath().resolve("x.jpg").toString(), "", " ", "."}) {
            assertThatThrownBy(() -> storage.save(key, new byte[]{1})).as(key).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> storage.load(key)).as(key).isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(root.resolve("secret.txt")).doesNotExist();
    }
}
