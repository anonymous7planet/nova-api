package com.nova.anonymousplanet.notification.integration;

import com.nova.anonymousplanet.messaging.consumer.idempotency.JdbcProcessedEventStore;
import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.repository.EmailHistoryRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.integration
 * fileName : FlywayMigrationTest
 * author : Jinhong Min
 * date : 2026-12-18
 * description :
 * 빈 MySQL 에서 Flyway 가 테이블을 만들고, 그 모양이 엔티티·nova-messaging 과 맞는지 확인한다.
 * - ddl-auto=validate 라서 SQL 과 엔티티가 다르면 이 테스트가 실패한다.
 * - Docker 가 꺼져 있으면 건너뛴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-18      Jinhong Min      최초 생성
 * ==============================================
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(classes = NotificationDbTestSupport.JpaConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.main.banner-mode=off")
class FlywayMigrationTest {

    @Container
    static final MySQLContainer MYSQL = NotificationDbTestSupport.mysql();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        for (String property : NotificationDbTestSupport.PROPERTIES) {
            String[] keyValue = property.split("=", 2);
            registry.add(keyValue[0], () -> keyValue[1]);
        }
        NotificationDbTestSupport.connect(registry, MYSQL);
    }

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EmailHistoryRepository emailHistoryRepository;

    @Test
    @DisplayName("빈 DB: 모든 SQL 이 실행되고 남은 것이 없다")
    void migratesEmptyDatabase() {
        assertThat(flyway.info().applied()).isNotEmpty()
                .allMatch(migration -> migration.getState().isApplied() && !migration.getState().isFailed());
        assertThat(flyway.info().applied()[0].getScript()).isEqualTo("V1__init.sql");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("메일 발송 이력: 이메일은 암호화해 저장하고 읽을 때 풀린다")
    void savesEmailHistory() {
        EmailHistoryEntity saved = emailHistoryRepository.saveAndFlush(EmailHistoryEntity.createPending(
                1L, "gildong@example.com", "member/welcome", "환영합니다", Map.of("name", "홍길동")));

        assertThat(emailHistoryRepository.findById(saved.getId())).get()
                .extracting(EmailHistoryEntity::getRecipientEmail).isEqualTo("gildong@example.com");
        assertThat(jdbc.queryForObject("select recipient_email from tb_email_history where email_history_id = ?",
                String.class, saved.getId())).isNotEqualTo("gildong@example.com");
    }

    @Test
    @DisplayName("Kafka 중복 처리 기록: nova-messaging 이 같은 이벤트를 두 번 기록하지 않는다")
    void processedEventTable() {
        JdbcProcessedEventStore store = new JdbcProcessedEventStore(jdbc);

        assertThat(store.markProcessed("test-group", "event-1", "user-events")).isTrue();
        assertThat(store.markProcessed("test-group", "event-1", "user-events")).isFalse();
    }

    @Test
    @DisplayName("JPA 로 만든 기존 DB: baseline-on-migrate 면 V1 을 건너뛰고 데이터를 지킨다")
    void keepsExistingDatabase() {
        // 로컬 DB 와 같은 상황: Flyway 기록 없이 테이블과 데이터만 있다 (다른 테스트와 섞이지 않게 DB 를 따로 쓴다)
        DriverManagerDataSource existing = new DriverManagerDataSource(
                MYSQL.getJdbcUrl().replace("/" + MYSQL.getDatabaseName(), "/existing_db") + "?createDatabaseIfNotExist=true",
                "root", MYSQL.getPassword());
        JdbcTemplate existingJdbc = new JdbcTemplate(existing);
        for (String table : new String[]{"tb_email_history", "tb_processed_event"}) {
            existingJdbc.execute("create table " + table + " like " + MYSQL.getDatabaseName() + "." + table);
        }
        existingJdbc.update("insert into tb_processed_event values ('old-group', 'old-event', 'user-events', now(6))");

        Flyway.configure().dataSource(existing).baselineOnMigrate(true).load().migrate();

        assertThat(existingJdbc.queryForObject("select type from flyway_schema_history where version = '1'", String.class)).isEqualTo("BASELINE");
        assertThat(existingJdbc.queryForObject("select count(*) from tb_processed_event", Integer.class)).isEqualTo(1);
    }
}
