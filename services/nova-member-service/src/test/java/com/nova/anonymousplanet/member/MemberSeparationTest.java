package com.nova.anonymousplanet.member;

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
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공통 인증 코드가 예시 회원 항목(auth.member)과 예시 코드(nova-sample)를 쓰지 않는지 확인한다.
 * 쓰기 시작하면 예시를 빼고 로그인만 가져갈 수 없으므로 실패한다.
 */
class MemberSeparationTest {

    private static final String BASE = "com.nova.anonymousplanet";

    /** 회원 코드가 쓸 수 있는 공통 서비스 → 쓸 수 있는 파일 (빈 목록이면 어디서나) */
    private static final Map<String, Set<String>> ALLOWED_SERVICES = Map.of();
    private static final Pattern ACCOUNT = Pattern.compile(
            "\\bUserEntity\\b|\\bUserPrivacyEntity\\b|\\bUserRepository\\b|\\btb_user\\b|\\btb_user_privacy\\b"
                    + "|com\\.nova\\.anonymousplanet\\.auth\\.(?:entity|repository)\\.[\\w.*]+");
    private static final Pattern SERVICE = Pattern.compile("com\\.nova\\.anonymousplanet\\.auth\\.service\\.(?:[a-z]\\w*\\.)*([A-Z]\\w*|\\*)");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    @Test
    @DisplayName("회원 코드는 계정 표·엔티티·저장소를 직접 쓰지 않고 AccountInternalClient 로만 다룬다 (샘플 데이터는 뺀다)")
    void memberDoesNotUseAccountDirectly() throws IOException {
        Path member = sourceRoot();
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
        assertThat(accountUses("AdminMemberController.java", auth + "service.MemberAccountService;")).isNotEmpty();
        assertThat(accountUses("A.java", "/** UserEntity */ // tb_user\n" + "import com.nova.anonymousplanet.client.account.AccountInternalClient; tb_user_profile UserProfileEntity")).isEmpty();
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
        String path = "src/main/java/" + BASE.replace('.', '/') + "/member";
        Path inModule = Path.of(path);
        return Files.isDirectory(inModule) ? inModule : Path.of("services/nova-member-service").resolve(path);
    }
}
