package com.nova.anonymousplanet.notification.integration;

import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.repository.EmailHistoryRepository;
import com.nova.anonymousplanet.persistence.configuration.NovaEncryptionAutoConfiguration;
import com.nova.anonymousplanet.persistence.configuration.NovaJpaAuditingAutoConfiguration;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.mysql.MySQLContainer;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.integration
 * fileName : NotificationDbTestSupport
 * author : Jinhong Min
 * date : 2026-12-18
 * description :
 * 진짜 MySQL 로 DB 를 확인하는 테스트의 공통 준비물
 * - 서비스 전체(Kafka·메일·Config 서버)를 띄우지 않고 DB·Flyway·JPA 만 띄운다
 * - 테이블은 Flyway 가 만들고, JPA 는 엔티티와 맞는지 검사만 한다 (ddl-auto=validate, 서버 설정과 같음)
 * - 이미지 버전은 docker/local/docker-compose.yml 과 맞춘다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-18      Jinhong Min      최초 생성
 * ==============================================
 */
public final class NotificationDbTestSupport {

    /** 서비스 설정(Config 서버 등)을 읽지 않고, 이 테스트에 필요한 값만 쓴다 */
    public static final String[] PROPERTIES = {
            "spring.config.location=optional:classpath:/no-config/",
            "spring.cloud.config.enabled=false",
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl",
            "nova.secret.encryption.key=test-only-key-0123456789abcdefgh", // 테스트 전용 값
            "nova.secret.encryption.salt=test-salt"
    };

    private NotificationDbTestSupport() {
    }

    public static MySQLContainer mysql() {
        return new MySQLContainer("mysql:8.0")
                .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci")
                .withTmpFs(Map.of("/var/lib/mysql", "rw"))  // 데이터를 디스크 대신 메모리에 두어 빨리 켠다
                .withStartupTimeoutSeconds(300);            // 느린 PC 에서도 기다려 준다
    }

    public static void connect(DynamicPropertyRegistry registry, MySQLContainer mysql) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Configuration
    @ImportAutoConfiguration({DataSourceAutoConfiguration.class, JdbcTemplateAutoConfiguration.class, FlywayAutoConfiguration.class,
            HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class,
            NovaEncryptionAutoConfiguration.class, NovaJpaAuditingAutoConfiguration.class})
    @EntityScan(basePackageClasses = EmailHistoryEntity.class)
    @EnableJpaRepositories(basePackageClasses = EmailHistoryRepository.class)
    public static class JpaConfig {
    }
}
