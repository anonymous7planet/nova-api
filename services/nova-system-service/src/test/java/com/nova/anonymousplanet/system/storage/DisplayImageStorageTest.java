package com.nova.anonymousplanet.system.storage;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("팝업·배너 이미지 저장 (DisplayImageStorage)")
class DisplayImageStorageTest {

    @TempDir
    Path dir;

    @Test
    @DisplayName("저장·읽기·삭제하고, 서버가 만든 모양이 아닌 이름은 읽지 않는다")
    void saveLoadDelete() {
        DisplayImageStorage storage = new DisplayImageStorage(dir.toString());
        String name = storage.save(new byte[]{1, 2}, "jpg");

        assertThat(storage.load(name)).hasValue(new byte[]{1, 2});
        assertThat(storage.load("../" + name)).isEmpty();
        assertThat(storage.load("passwd")).isEmpty();
        storage.delete(name);
        assertThat(storage.load(name)).isEmpty();
    }
}
