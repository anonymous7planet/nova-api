package com.nova.anonymousplanet.notification.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import com.nova.anonymousplanet.notification.configuration.EmailConfiguration;
import com.nova.anonymousplanet.notification.configuration.EmailProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 템플릿 파일 → 메일 제목·본문 변환 테스트. 실제 파일을 임시 폴더에 올려 확인한다.
 */
class EmailTemplateRendererTest {

    @TempDir
    Path templateDir;

    private EmailTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        EmailProperties properties = new EmailProperties();
        properties.setExternalTemplatePath(templateDir.toString());
        properties.setTemplateCache(true); // 운영 설정과 같게: 캐시를 켜도 올린 파일이 반영되어야 한다
        renderer = new EmailTemplateRenderer(new EmailConfiguration(properties).thymeleafTemplateEngine(), properties);
    }

    private void upload(String path, String title, String body) throws IOException {
        Path file = templateDir.resolve(path + ".html");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "<html><head><title>" + title + "</title></head><body>" + body + "</body></html>");
    }

    @Test
    @DisplayName("서버에 올린 파일에 값을 채우고 title을 제목으로 쓴다")
    void rendersUploadedFile() throws IOException {
        upload("event/event-1", "봄 &amp; 여름\n 할인", "<p th:text=\"${name}\">이름</p>");

        RenderedEmail email = renderer.render("event/event-1", Map.of("name", "<b>홍길동</b>"));

        assertThat(email.subject()).isEqualTo("봄 & 여름 할인");
        assertThat(email.html()).contains("&lt;b&gt;홍길동&lt;/b&gt;"); // 값에 든 HTML은 글자로 처리
    }

    @Test
    @DisplayName("파일을 다시 올리면 재시작 없이 바로 바뀐다")
    void reflectsReplacedFile() throws IOException {
        upload("event/event-1", "첫 번째", "");
        assertThat(renderer.render("event/event-1", Map.of()).subject()).isEqualTo("첫 번째");

        upload("event/event-1", "두 번째", "");
        assertThat(renderer.render("event/event-1", Map.of()).subject()).isEqualTo("두 번째");
    }

    @Test
    @DisplayName("기본 템플릿을 한 번 쓴 뒤에 같은 이름의 파일을 올려도 올린 파일을 쓴다")
    void uploadedFileOverridesDefault() throws IOException {
        Map<String, Object> variables = Map.of("email", "a@example.com");
        assertThat(renderer.render("member/welcome", variables).subject()).isEqualTo("가입을 환영합니다");

        upload("member/welcome", "새 환영 메일", "");
        assertThat(renderer.render("member/welcome", variables).subject()).isEqualTo("새 환영 메일");
    }

    @Test
    @DisplayName("가입 승인·반려 메일(auth 서비스의 AuthEmail): 반려 사유를 넣고 HTML 은 글자로 처리한다")
    void signupReviewTemplates() {
        assertThat(renderer.render("auth/signup-approved", Map.of()).subject()).isEqualTo("가입 승인 안내");
        RenderedEmail rejected = renderer.render("auth/signup-rejected", Map.of("reason", "<사진>"));
        assertThat(rejected.subject()).isEqualTo("가입 반려 안내");
        assertThat(rejected.html()).contains("&lt;사진&gt;");
        assertThat(renderer.render("auth/password-reset-by-admin", Map.of()).subject()).isEqualTo("비밀번호 초기화 안내");
    }

    @Test
    @DisplayName("비밀번호 찾기 메일(auth 서비스의 AuthEmail)은 기본 템플릿에 번호와 유효 시간을 채운다")
    void passwordResetCodeTemplate() {
        RenderedEmail email = renderer.render("auth/password-reset-code", Map.of("code", "012345", "expireMinutes", 7));

        assertThat(email.subject()).isEqualTo("비밀번호 찾기 인증번호");
        assertThat(email.html()).contains("012345").contains("<span>7</span>분");
    }

    @ParameterizedTest
    @EnumSource(MemberEmail.class)
    @DisplayName("회원 메일은 모두 기본 템플릿이 있고, 필수 값만으로 만들어진다")
    void memberEmailsHaveDefaultTemplate(MemberEmail template) {
        Map<String, Object> variables = template.getRequiredVariables().stream()
                .collect(Collectors.toMap(name -> name, name -> "value-of-" + name));

        RenderedEmail email = renderer.render(template.getPath(), variables);

        assertThat(email.subject()).isNotBlank();
        template.getRequiredVariables().forEach(name -> assertThat(email.html()).contains("value-of-" + name));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../secret", "member/../../secret", "/etc/passwd", "C:/secret", "member\\welcome", ""})
    @DisplayName("템플릿 폴더 밖을 가리킬 수 있는 이름은 거부한다")
    void rejectsUnsafePath(String path) {
        assertThatThrownBy(() -> renderer.render(path, Map.of())).isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("파일이 없으면 템플릿 없음 오류가 난다")
    void missingFile() {
        assertThatThrownBy(() -> renderer.render("event/event-3", Map.of())).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("title이 비어 있으면 제목 없는 메일을 보내지 않고 오류를 낸다")
    void emptyTitle() throws IOException {
        upload("event/event-2", " ", "본문");
        assertThatThrownBy(() -> renderer.render("event/event-2", Map.of())).isInstanceOf(ServerException.class);
    }
}
