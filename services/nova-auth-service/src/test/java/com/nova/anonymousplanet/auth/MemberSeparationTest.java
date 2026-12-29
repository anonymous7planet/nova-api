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
            BASE.replace(".", "\\.") + "\\.(?:auth\\.member|auth\\.signup|sample)\\.[\\w.]*\\w");

    @Test
    @DisplayName("공통 인증 코드는 예시 회원 항목을 쓰지 않는다")
    void commonAuthDoesNotUseExample() throws IOException {
        Path source = sourceRoot();
        Path member = source.resolve("member");
        Path signup = source.resolve("signup");
        assertThat(member).as("예시 회원 패키지").isDirectory();
        assertThat(signup).as("예시 가입 패키지").isDirectory();

        List<Path> common;
        try (Stream<Path> files = Files.walk(source)) {
            common = files.filter(file -> file.toString().endsWith(".java") && !file.startsWith(member) && !file.startsWith(signup)).toList();
        }
        assertThat(common).as("검사할 파일을 찾았는지").hasSizeGreaterThan(20);

        Map<String, Set<String>> violations = new TreeMap<>();
        for (Path file : common) {
            Set<String> used = new TreeSet<>();
            Matcher matcher = EXAMPLE.matcher(Files.readString(file));
            while (matcher.find()) {
                used.add(matcher.group());
            }
            if (!used.isEmpty()) {
                violations.put(source.relativize(file).toString(), used);
            }
        }
        assertThat(violations).as("예시를 쓰는 공통 파일").isEmpty();
    }

    @Test
    @DisplayName("가입 코드(auth.signup)와 회원 코드(auth.member)는 서로 쓰지 않는다. 회원 코드는 따로 떼어 낸다")
    void signupAndMemberAreSeparate() throws IOException {
        assertThat(uses(sourceRoot().resolve("signup"), "auth.member.")).as("회원 코드를 쓰는 가입 파일").isEmpty();
        assertThat(uses(sourceRoot().resolve("member"), "auth.signup.")).as("가입 코드를 쓰는 회원 파일").isEmpty();
    }

    private static List<Path> uses(Path directory, String packageName) throws IOException {
        List<Path> found = new java.util.ArrayList<>();
        try (Stream<Path> walk = Files.walk(directory)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (Files.readString(file).contains(BASE + "." + packageName)) {
                    found.add(file);
                }
            }
        }
        return found;
    }

    /** 회원 코드가 쓸 수 있는 공통 서비스 → 쓸 수 있는 파일 (빈 목록이면 어디서나) */
    private static final Map<String, Set<String>> ALLOWED_SERVICES = Map.of(
            "MemberAccountService", Set.of(),
            "AccountEvent", Set.of("MemberAccountCopier.java"),
            "UserSuspensionService", Set.of("AdminMemberController.java"),
            "JwtRefreshTokenStore", Set.of("ChatSocketHandler.java"));
    private static final Pattern ACCOUNT = Pattern.compile(
            "\\bUserEntity\\b|\\bUserPrivacyEntity\\b|\\bUserRepository\\b|\\btb_user\\b|\\btb_user_privacy\\b"
                    + "|com\\.nova\\.anonymousplanet\\.auth\\.(?:entity|repository)\\.[\\w.*]+");
    private static final Pattern SERVICE = Pattern.compile("com\\.nova\\.anonymousplanet\\.auth\\.service\\.(?:[a-z]\\w*\\.)*([A-Z]\\w*|\\*)");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    @Test
    @DisplayName("회원 코드는 계정 표·엔티티·저장소를 직접 쓰지 않고 MemberAccountService 로만 다룬다 (샘플 데이터는 뺀다)")
    void memberDoesNotUseAccountDirectly() throws IOException {
        Path member = sourceRoot().resolve("member");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(member)) {
            files = walk.filter(file -> file.toString().endsWith(".java") && !file.startsWith(member.resolve("sample"))).toList();
        }
        assertThat(files).as("검사할 파일을 찾았는지").hasSizeGreaterThan(100);

        Map<String, Set<String>> violations = new TreeMap<>();
        for (Path file : files) {
            Set<String> used = accountUses(file.getFileName().toString(), Files.readString(file));
            if (!used.isEmpty()) {
                violations.put(member.relativize(file).toString(), used);
            }
        }
        assertThat(violations).as("계정을 직접 쓰는 회원 파일").isEmpty();
    }

    @Test
    @DisplayName("검사 규칙: 직접 쓰면 잡고, 주석과 이름이 비슷한 회원 표·엔티티는 잡지 않는다")
    void accountRule() {
        String auth = "import com.nova.anonymousplanet.auth.";
        assertThat(accountUses("A.java", auth + "entity.UserEntity;")).isNotEmpty();
        assertThat(accountUses("A.java", auth + "repository.*;")).isNotEmpty();
        assertThat(accountUses("A.java", "\"select 1 from tb_user u\"")).containsExactly("tb_user");
        assertThat(accountUses("A.java", auth + "service.UserAuthService;")).containsExactly("UserAuthService");
        assertThat(accountUses("A.java", auth + "service.*;")).containsExactly("*");
        assertThat(accountUses("AdminMemberController.java", auth + "service.UserSuspensionService;")).isEmpty();
        assertThat(accountUses("A.java", "/** UserEntity */ // tb_user\n" + auth + "service.MemberAccountService; tb_user_profile UserProfileEntity")).isEmpty();
    }

    private static Set<String> accountUses(String fileName, String source) {
        String code = COMMENT.matcher(source).replaceAll("");
        Set<String> used = new TreeSet<>();
        ACCOUNT.matcher(code).results().forEach(match -> used.add(match.group()));
        SERVICE.matcher(code).results().map(match -> match.group(1)).forEach(service -> {
            Set<String> allowed = ALLOWED_SERVICES.get(service);
            if (allowed == null || !allowed.isEmpty() && !allowed.contains(fileName)) {
                used.add(service);
            }
        });
        return used;
    }

    /** Gradle은 모듈 폴더에서, IntelliJ는 루트 폴더에서 실행할 수 있다 */
    private static Path sourceRoot() {
        String path = "src/main/java/" + BASE.replace('.', '/') + "/auth";
        Path inModule = Path.of(path);
        return Files.isDirectory(inModule) ? inModule : Path.of("services/nova-auth-service").resolve(path);
    }
}
