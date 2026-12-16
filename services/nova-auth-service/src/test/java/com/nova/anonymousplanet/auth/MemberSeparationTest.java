package com.nova.anonymousplanet.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공통 인증 코드가 예시 회원 항목(auth.member)과 예시 코드(nova-sample)를 쓰지 않는지 확인한다.
 * 쓰기 시작하면 예시를 빼고 로그인만 가져갈 수 없으므로 실패한다.
 */
class MemberSeparationTest {

    private static final String BASE = "com.nova.anonymousplanet";
    private static final Pattern EXAMPLE = Pattern.compile(
            BASE.replace(".", "\\.") + "\\.(?:auth\\.member|sample)\\.[\\w.]*\\w");

    /** 아직 계정 표(tb_user)에 남아 있는 예시 값. DB 변경이 필요해 따로 옮긴다. 여기에 새로 추가하지 않는다. */
    private static final Set<String> REMAINING = Set.of(
            BASE + ".sample.constant.LoginProviderCode",
            BASE + ".sample.constant.ServiceModeCode");

    @Test
    @DisplayName("공통 인증 코드는 예시 회원 항목을 쓰지 않는다")
    void commonAuthDoesNotUseExample() throws IOException {
        Path source = sourceRoot();
        Path member = source.resolve("member");
        assertThat(member).as("예시 회원 패키지").isDirectory();

        List<Path> common;
        try (Stream<Path> files = Files.walk(source)) {
            common = files.filter(file -> file.toString().endsWith(".java") && !file.startsWith(member)).toList();
        }
        assertThat(common).as("검사할 파일을 찾았는지").hasSizeGreaterThan(20);

        Map<String, Set<String>> violations = new TreeMap<>();
        for (Path file : common) {
            Set<String> used = new TreeSet<>();
            Matcher matcher = EXAMPLE.matcher(Files.readString(file));
            while (matcher.find()) {
                used.add(matcher.group());
            }
            used.removeAll(REMAINING);
            if (!used.isEmpty()) {
                violations.put(source.relativize(file).toString(), used);
            }
        }
        assertThat(violations).as("예시를 쓰는 공통 파일").isEmpty();
    }

    /** Gradle은 모듈 폴더에서, IntelliJ는 루트 폴더에서 실행할 수 있다 */
    private static Path sourceRoot() {
        String path = "src/main/java/" + BASE.replace('.', '/') + "/auth";
        Path inModule = Path.of(path);
        return Files.isDirectory(inModule) ? inModule : Path.of("services/nova-auth-service").resolve(path);
    }
}
