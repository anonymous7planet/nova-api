package com.nova.anonymousplanet.member.integration;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessage;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessageSender;
import com.nova.anonymousplanet.messaging.topic.AdminActivityTopic;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.integration
 * fileName : FlywayMigrationTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 빈 MySQL 에서 회원 서비스가 켜지고 표가 만들어지는지, 이벤트가 Outbox 를 거쳐 나가는지 확인한다
 * - Docker 가 꺼져 있으면 건너뛴다. 이미지 버전은 docker/local/docker-compose.yml 과 맞춘다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.jpa.open-in-view=false",
                "spring.kafka.consumer.group-id=nova-member-service",
                "spring.kafka.listener.auto-startup=false",
                "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl",
                "nova.security.x-gateway-secret=test-gateway-secret",
                "nova.security.allowed-ips=127.0.0.1,::1",
                "nova.secret.encryption.key=test-encryption-key-0123456789ab", // 테스트 전용 값, 정확히 32바이트
                "nova.secret.encryption.salt=test-salt-0123456789"
        })
class FlywayMigrationTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci")
            .withTmpFs(Map.of("/var/lib/mysql", "rw"))  // 데이터를 디스크 대신 메모리에 두어 빨리 켠다
            .withStartupTimeoutSeconds(300);            // 느린 PC 에서도 기다려 준다

    @Autowired
    Flyway flyway;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    OutboxEventPublisher outboxEventPublisher;

    @Autowired
    TransactionTemplate transaction;

    @MockitoBean // Kafka 없이 보낸 내용만 확인한다
    OutboxMessageSender outboxMessageSender;

    @Test
    @DisplayName("빈 DB: 모든 SQL 이 실행되고 남은 것이 없다")
    void migratesEmptyDatabase() {
        assertThat(flyway.info().applied()).isNotEmpty()
                .allMatch(migration -> migration.getState().isApplied() && !migration.getState().isFailed());
        assertThat(flyway.info().applied()[0].getScript()).isEqualTo("V1__init.sql");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("이벤트는 DB 에 저장된 뒤 보내지고, 보내면 지워진다. 업무가 취소되면 보내지 않는다")
    void outbox() throws Exception {
        List<String> sent = new CopyOnWriteArrayList<>();
        doAnswer(call -> sent.add(call.getArgument(0, OutboxMessage.class).payload())).when(outboxMessageSender).send(any());

        transaction.executeWithoutResult(status -> {
            outboxEventPublisher.publish(NovaEvent.of(AdminActivityTopic.RECORDED, "cancelled"));
            status.setRollbackOnly();
        });
        transaction.executeWithoutResult(status -> outboxEventPublisher.publish(NovaEvent.of(AdminActivityTopic.RECORDED, "saved")));

        for (int i = 0; i < 100 && count() + (sent.isEmpty() ? 1 : 0) > 0; i++) {
            Thread.sleep(100); // OutboxRelay 가 1초마다 보낸다
        }
        assertThat(sent).singleElement().asString().contains("saved");
        assertThat(count()).isZero();
    }

    private int count() {
        return jdbc.queryForObject("select count(*) from tb_outbox_event", Integer.class);
    }
}
