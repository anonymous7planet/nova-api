package com.nova.anonymousplanet.sample;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 공통 코드가 예시 코드를 쓰지 않는지 확인한다.
 * 쓰기 시작하면 nova-sample을 빼고 가져갈 수 없으므로 테스트가 실패한다.
 */
class SampleDependencyTest {

    private static final String SAMPLE_PACKAGE = "com.nova.anonymousplanet.sample";
    private static final String SAMPLE_MODULE = "nova-sample";

    /** Gradle은 루트 경로를 넘겨준다. 없으면 실행 폴더의 위쪽에서 settings.gradle을 찾는다. */
    private final Path root = findRoot();

    @Test
    @DisplayName("공통 라이브러리와 인프라 서버는 예시 코드를 쓰지 않는다")
    void commonModulesDoNotUseSample() {
        List<Path> files = commonFiles();

        assertThat(files).as("검사할 파일을 찾았는지").hasSizeGreaterThan(100);
        assertThat(files).filteredOn(SampleDependencyTest::usesSample).as("예시 코드를 쓰는 공통 파일").isEmpty();
    }

    private List<Path> commonFiles() {
        return Stream.of("library", "infra")
                .flatMap(group -> list(root.resolve(group)))
                .filter(module -> !module.getFileName().toString().equals(SAMPLE_MODULE))
                .flatMap(module -> Stream.concat(
                        Stream.of(module.resolve("build.gradle")).filter(Files::exists),
                        javaFiles(module.resolve("src"))))
                .toList();
    }

    private static boolean usesSample(Path file) {
        try {
            String text = Files.readString(file);
            return file.toString().endsWith(".java")
                    ? text.contains(SAMPLE_PACKAGE)
                    : text.contains(":library:" + SAMPLE_MODULE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Stream<Path> list(Path folder) {
        try (Stream<Path> children = Files.list(folder)) {
            return children.filter(Files::isDirectory).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Stream<Path> javaFiles(Path folder) {
        if (!Files.exists(folder)) {
            return Stream.empty();
        }
        try (Stream<Path> children = Files.walk(folder)) {
            return children.filter(path -> path.toString().endsWith(".java")).toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path findRoot() {
        String given = System.getProperty("nova.root-dir");
        Path path = Path.of(given != null ? given : "").toAbsolutePath();
        while (path != null && !Files.exists(path.resolve("settings.gradle"))) {
            path = path.getParent();
        }
        assertThat(path).as("settings.gradle이 있는 루트 폴더").isNotNull();
        return path;
    }
}
