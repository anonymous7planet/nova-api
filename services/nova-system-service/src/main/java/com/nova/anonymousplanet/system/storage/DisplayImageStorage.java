package com.nova.anonymousplanet.system.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.storage
 * fileName : DisplayImageStorage
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 팝업·배너 이미지 파일 저장 (nova.storage.display-image.dir). 이름은 서버가 만들고 같은 이름을 다시 쓰지 않는다. 서버가 여러 대면 공유 디스크가 필요하다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
public class DisplayImageStorage {

    /** 이 모양의 이름만 읽고 지운다. 폴더 밖으로 나가는 이름을 막는다 */
    private static final Pattern FILE_NAME = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\\.(jpg|png)");

    private final Path root;

    public DisplayImageStorage(@Value("${nova.storage.display-image.dir:./data/display-images}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    /** 저장하고 새 파일 이름을 돌려준다 */
    public String save(byte[] content, String extension) {
        String fileName = UUID.randomUUID() + "." + extension;
        try {
            Files.createDirectories(root);
            Files.write(root.resolve(fileName), content);
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 저장 실패: " + fileName, e);
        }
        return fileName;
    }

    public Optional<byte[]> load(String fileName) {
        if (!FILE_NAME.matcher(fileName).matches() || !Files.isRegularFile(root.resolve(fileName))) {
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(root.resolve(fileName)));
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 읽기 실패: " + fileName, e);
        }
    }

    public void delete(String fileName) {
        if (fileName == null || !FILE_NAME.matcher(fileName).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(root.resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException("이미지 삭제 실패: " + fileName, e);
        }
    }
}
