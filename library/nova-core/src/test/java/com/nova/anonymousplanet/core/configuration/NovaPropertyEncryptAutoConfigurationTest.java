package com.nova.anonymousplanet.core.configuration;

import org.jasypt.encryption.StringEncryptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaPropertyEncryptAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 설정 값 암호화(Jasypt) auto-configuration이 비밀번호가 있을 때만 켜지는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaPropertyEncryptAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NovaPropertyEncryptAutoConfiguration.class));

    @Test
    @DisplayName("jasypt.encryptor.password가 없으면 켜지지 않는다")
    void notActivatedWithoutPassword() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(NovaPropertyEncryptAutoConfiguration.class);
            assertThat(context).doesNotHaveBean("jasyptStringEncryptor");
        });
    }

    @Test
    @DisplayName("비밀번호가 있으면 jasyptStringEncryptor를 등록하고, 암호화한 값을 다시 복호화할 수 있다")
    void encryptorRoundTrip() {
        runner.withPropertyValues("jasypt.encryptor.password=test-only-password")
                .run(context -> {
                    StringEncryptor encryptor = context.getBean("jasyptStringEncryptor", StringEncryptor.class);
                    String encrypted = encryptor.encrypt("plain-value");

                    assertThat(encrypted).isNotEqualTo("plain-value");
                    assertThat(encryptor.decrypt(encrypted)).isEqualTo("plain-value");
                });
    }

    @Test
    @DisplayName("서비스가 jasyptStringEncryptor를 직접 등록하면 그것을 쓴다")
    void customEncryptorWins() {
        StringEncryptor custom = new StringEncryptor() {
            @Override
            public String encrypt(String message) {
                return message;
            }

            @Override
            public String decrypt(String encryptedMessage) {
                return encryptedMessage;
            }
        };
        runner.withPropertyValues("jasypt.encryptor.password=test-only-password")
                .withBean("jasyptStringEncryptor", StringEncryptor.class, () -> custom)
                .run(context -> assertThat(context.getBean("jasyptStringEncryptor")).isSameAs(custom));
    }
}
