package com.nova.anonymousplanet.system;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.context.annotation.ComponentScan;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system
 * fileName : NovaLibraryAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 서비스가 공통 라이브러리를 컴포넌트 스캔 없이 auto-configuration으로 받는지 검증
 * - 서비스 실행 classpath에 공통 라이브러리 auto-configuration이 모두 등록되어 있다
 * - Application 클래스에 @ComponentScan·@EntityScan을 다시 넣지 않는다
 *   (넣으면 서비스 패키지 밖의 클래스까지 스캔되어 auto-configuration의 조건이 무시될 수 있다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaLibraryAutoConfigurationTest {

    private static final List<String> NOVA_AUTO_CONFIGURATIONS = List.of(
            "com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration",
            "com.nova.anonymousplanet.core.configuration.NovaPropertyEncryptAutoConfiguration",
            "com.nova.anonymousplanet.client.configuration.NovaFeignAutoConfiguration",
            "com.nova.anonymousplanet.logging.configuration.NovaLoggingServletAutoConfiguration",
            "com.nova.anonymousplanet.logging.configuration.NovaLoggingReactiveAutoConfiguration",
            "com.nova.anonymousplanet.logging.configuration.NovaLoggingTaskAutoConfiguration",
            "com.nova.anonymousplanet.web.configuration.NovaWebMvcAutoConfiguration",
            "com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration",
            "com.nova.anonymousplanet.web.configuration.NovaAsyncAutoConfiguration",
            "com.nova.anonymousplanet.web.configuration.NovaSwaggerAutoConfiguration",
            "com.nova.anonymousplanet.persistence.configuration.NovaJpaAutoConfiguration",
            "com.nova.anonymousplanet.persistence.configuration.NovaJpaAuditingAutoConfiguration",
            "com.nova.anonymousplanet.persistence.configuration.NovaEncryptionAutoConfiguration",
            "com.nova.anonymousplanet.security.configuration.XssAutoConfiguration",
            "com.nova.anonymousplanet.security.configuration.XssWebMvcAutoConfiguration",
            "com.nova.anonymousplanet.security.configuration.NovaSecurityAutoConfiguration",
            "com.nova.anonymousplanet.security.configuration.NovaAdminActivityAutoConfiguration",
            "com.nova.anonymousplanet.messaging.configuration.NovaKafkaAutoConfiguration");

    @Test
    @DisplayName("서비스 classpath에 공통 라이브러리 auto-configuration 18개가 모두 등록되어 있다")
    void allLibraryAutoConfigurationsRegistered() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .containsAll(NOVA_AUTO_CONFIGURATIONS);
    }

    @Test
    @DisplayName("Application 클래스는 @ComponentScan·@EntityScan 없이 자기 패키지만 스캔한다")
    void applicationDoesNotScanLibraries() {
        assertThat(SystemServiceApplication.class.isAnnotationPresent(ComponentScan.class)).isFalse();
        assertThat(SystemServiceApplication.class.isAnnotationPresent(EntityScan.class)).isFalse();
    }
}
