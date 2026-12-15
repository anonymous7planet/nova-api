package com.nova.anonymousplanet.notification.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * 메일 계정 정보가 코드에 박혀 있지 않고, 설정으로 넣은 값만 쓰이는지 확인한다.
 */
class EmailPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    @DisplayName("설정이 없으면 메일 계정과 비밀번호는 비어 있다 (코드에 기본값을 두지 않는다)")
    void credentialsHaveNoDefault() {
        EmailProperties properties = new EmailProperties();

        assertThat(properties.getUsername().isEmpty()).as("계정 기본값이 비어 있는가").isTrue();
        assertThat(properties.getPassword().isEmpty()).as("비밀번호 기본값이 비어 있는가").isTrue();
    }

    @Test
    @DisplayName("설정으로 넣은 계정과 비밀번호가 메일 발송기에 전달된다")
    void configuredCredentialsAreUsed() {
        contextRunner.withPropertyValues(
                "nova.notification.email.enabled=true",
                "nova.notification.email.username=test-user",
                "nova.notification.email.password=test-password"
        ).run(context -> {
            assertThat(context).hasNotFailed();
            JavaMailSenderImpl sender = context.getBean(JavaMailSenderImpl.class);
            assertThat(sender.getUsername()).isEqualTo("test-user");
            assertThat(sender.getPassword()).isEqualTo("test-password");
        });
    }

    @Configuration
    @EnableConfigurationProperties
    @Import({EmailProperties.class, EmailConfiguration.class})
    static class TestConfiguration {
    }
}
