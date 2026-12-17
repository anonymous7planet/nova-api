package com.nova.anonymousplanet.system.integration;

import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.integration
 * fileName : FlywayMigrationTest
 * author : Jinhong Min
 * date : 2026-12-17
 * description :
 * 빈 MySQL 에서 Flyway 가 테이블을 만들고, 그 모양이 엔티티와 맞는지 확인한다.
 * - ddl-auto=validate 라서 SQL 과 엔티티가 다르면 서비스가 켜지지 않고 이 테스트가 실패한다.
 * - Docker 가 꺼져 있으면 건너뛴다. 이미지 버전은 docker/local/docker-compose.yml 과 맞춘다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-17      Jinhong Min      최초 생성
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
    CommonCodeRepository commonCodeRepository;

    @Test
    @DisplayName("빈 DB: 모든 SQL 이 실행되고 남은 것이 없다")
    void migratesEmptyDatabase() {
        assertThat(flyway.info().applied()).isNotEmpty()
                .allMatch(migration -> migration.getState().isApplied() && !migration.getState().isFailed());
        assertThat(flyway.info().applied()[0].getScript()).isEqualTo("V1__init.sql");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("Flyway 가 만든 테이블에 부모·자식 코드를 저장하고 읽는다")
    void savesAndReads() {
        CommonCodeEntity parent = commonCodeRepository.saveAndFlush(
                CommonCodeEntity.create("T_HOBBY", "HOBBY", "취미", "Hobby", "趣味", "爱好", null, 1));
        commonCodeRepository.saveAndFlush(
                CommonCodeEntity.create("T_SOCCER", "HOBBY", "축구", "Soccer", null, null, parent, 2));

        assertThat(jdbc.queryForMap("select code_name, parent_code_id, is_used from tb_common_code where code_id = 'T_SOCCER'"))
                .containsEntry("code_name", "축구")
                .containsEntry("parent_code_id", "T_HOBBY")
                .containsEntry("is_used", "Y");
    }

    @Test
    @DisplayName("JPA 로 만든 기존 DB: baseline-on-migrate 면 V1 을 건너뛰고 데이터를 지킨다")
    void keepsExistingDatabase() {
        // 로컬 DB 와 같은 상황: Flyway 기록 없이 테이블과 데이터만 있다 (다른 테스트와 섞이지 않게 DB 를 따로 쓴다)
        DriverManagerDataSource existing = new DriverManagerDataSource(
                MYSQL.getJdbcUrl().replace("/" + MYSQL.getDatabaseName(), "/existing_db") + "?createDatabaseIfNotExist=true",
                "root", MYSQL.getPassword());
        JdbcTemplate existingJdbc = new JdbcTemplate(existing);
        existingJdbc.execute("create table tb_common_code like " + MYSQL.getDatabaseName() + ".tb_common_code");
        existingJdbc.update("insert into tb_common_code (code_id, group_code, code_name, code_name_en) values ('T_OLD', 'OLD', '기존', 'Old')");

        Flyway.configure().dataSource(existing).baselineOnMigrate(true).load().migrate();

        assertThat(existingJdbc.queryForObject("select type from flyway_schema_history where version = '1'", String.class)).isEqualTo("BASELINE");
        assertThat(existingJdbc.queryForObject("select count(*) from tb_common_code", Integer.class)).isEqualTo(1);
    }
}
