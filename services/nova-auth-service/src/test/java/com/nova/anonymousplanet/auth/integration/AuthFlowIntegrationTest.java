package com.nova.anonymousplanet.auth.integration;

import com.nova.anonymousplanet.messaging.topic.AccountTopic;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.signup.configuration.MemberSignupProperties;
import com.nova.anonymousplanet.auth.signup.service.SignupEmailService;
import com.nova.anonymousplanet.auth.signup.service.SignupLimitService;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.EmailVerificationService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessage;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessageSender;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 인증 서비스 통합 테스트: 실제 서비스를 진짜 MySQL·Redis 와 함께 띄우고 HTTP 로 호출한다.
 * - Docker 가 꺼져 있으면 건너뛴다. CI 에서는 DockerInCiTest 가 Docker 유무를 확인한다.
 * - 이미지 버전은 docker/local/docker-compose.yml 과 맞춘다.
 * - 키·비밀번호는 모두 테스트 전용 값이다. Kafka 는 띄우지 않고, Outbox의 전송기(OutboxMessageSender)를 가짜로 바꿔 보낸 내용만 확인한다.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.cloud.config.enabled=false",
                "spring.cloud.bus.enabled=false",
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "spring.jpa.hibernate.ddl-auto=validate", // 테이블은 Flyway 가 만들고, JPA 는 엔티티와 맞는지 검사만 한다 (서버 설정과 같음)
                "spring.jpa.open-in-view=false",
                "spring.kafka.consumer.group-id=nova-auth-service-group",
                "spring.kafka.listener.auto-startup=false", // Kafka 없이 띄운다
                "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl",
                "nova.security.x-gateway-secret=" + AuthFlowIntegrationTest.GATEWAY_SECRET,
                "nova.security.allowed-ips=127.0.0.1,::1",
                "nova.auth.jwt.issuer=nova-auth-service",
                "nova.auth.jwt.audience=nova-api",
                "nova.auth.jwt.access-token.expiration=15m",
                "nova.auth.jwt.refresh-token.secret=test-refresh-secret-key-0123456789-abcdef",
                "nova.auth.jwt.refresh-token.expiration=14d"
        })
class AuthFlowIntegrationTest {

    static final String GATEWAY_SECRET = "test-gateway-secret";

    private static final String PASSWORD = "Test1234!@";

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci")
            .withTmpFs(Map.of("/var/lib/mysql", "rw"))  // 데이터를 디스크 대신 메모리에 두어 빨리 켠다 (테스트가 끝나면 버리는 데이터)
            .withStartupTimeoutSeconds(300);            // 느린 PC 에서도 기다려 준다

    @Container
    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    org.springframework.beans.factory.config.AutowireCapableBeanFactory beanFactory;

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    UserRepository userRepository;

    @Autowired
    com.nova.anonymousplanet.auth.service.LocalAccountInternalClient localAccountClient;

    @Autowired
    FakeOutboxSender outboxMessageSender;

    /**
     * 가짜 전송기. mock 을 쓰지 않는다: Outbox 는 다른 스레드에서 보내므로, mock 을 설정하는 순간에 호출되면
     * Mockito 가 UnfinishedStubbingException 을 던진다.
     */
    static class FakeOutboxSender implements OutboxMessageSender {

        volatile OutboxMessageSender behavior = message -> { };

        @Override
        public void send(OutboxMessage message) throws Exception {
            behavior.send(message);
        }
    }

    @TestConfiguration
    static class OutboxFakeConfiguration {

        @Bean
        FakeOutboxSender outboxMessageSender() {
            return new FakeOutboxSender();
        }
    }

    @Autowired
    private com.nova.anonymousplanet.persistence.crypto.EncryptionProvider encryption;

    @Autowired
    private com.nova.anonymousplanet.auth.service.AdminActivityService adminActivityService;

    @MockitoBean
    EmailEventProducer emailEventProducer;

    @DynamicPropertySource
    static void testKeys(DynamicPropertyRegistry properties) throws NoSuchAlgorithmException {
        KeyPairGenerator rsa = KeyPairGenerator.getInstance("RSA");
        rsa.initialize(2048);
        String privateKey = Base64.getEncoder().encodeToString(rsa.generateKeyPair().getPrivate().getEncoded());
        properties.add("nova.auth.jwt.access-token.private-key", () -> privateKey);
        properties.add("nova.secret.encryption.key", () -> "test-encryption-key-0123456789ab"); // 정확히 32바이트
        properties.add("nova.secret.encryption.salt", () -> "test-salt-0123456789");
        properties.add("nova.storage.profile-image.dir", () -> IMAGE_DIR.toString());
        properties.add("nova.auth.withdrawal.purge-after", () -> "6m"); // 탈퇴 회원 개인정보 삭제까지 확인
        properties.add("nova.auth.report-evidence.purge-after", () -> "2y");
        properties.add("nova.auth.guest-inquiry.purge-after", () -> "1y");
        properties.add("nova.auth.withdrawal.rejoin-after", () -> "30d"); // 재가입 허용 흐름까지 확인 (기본은 막기)
        properties.add("nova.auth.initial-admin.login-id", () -> ADMIN_LOGIN_ID);
        properties.add("nova.auth.initial-admin.password", () -> ADMIN_PASSWORD);
    }

    /** 서버 시작 때 만들어지는 첫 관리자 */
    static final String ADMIN_LOGIN_ID = "planet01";

    static final String ADMIN_PASSWORD = "Admin1234!@";

    /** 프로필 사진 저장 폴더 (테스트마다 새 임시 폴더) */
    static final Path IMAGE_DIR = tempDir();

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("nova-profile-images");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Autowired
    Flyway flyway;

    @Test
    @DisplayName("Flyway: 빈 DB 에 모든 SQL 이 실행되고 남은 것이 없다")
    void flywayMigratesEmptyDatabase() {
        assertThat(flyway.info().applied()).isNotEmpty()
                .allMatch(migration -> migration.getState().isApplied() && !migration.getState().isFailed());
        assertThat(flyway.info().applied()[0].getScript()).isEqualTo("V1__init.sql");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    @DisplayName("Flyway V2: 암호화해서 저장하는 개인정보 칸(email·phoneNumber·ci·name)은 512자다")
    void encryptedColumnsAreWide() {
        List<Integer> lengths = jdbc.queryForList(
                "select character_maximum_length from information_schema.columns where table_schema = database()"
                        + " and table_name = 'tb_user_privacy' and column_name in ('email', 'phoneNumber', 'ci', 'name')", Integer.class);
        assertThat(lengths).hasSize(4).containsOnly(512);
    }

    @Test
    @DisplayName("실제 길이의 본인인증 CI(88자)와 긴 이메일도 가입된다 (암호화하면 100자를 넘는 값)")
    void signupWithRealLengthCi() throws Exception {
        String ci = "A".repeat(86) + "==";
        String email = "a".repeat(60) + "@example.com";
        signupAndActivate(email, "01011110021", ci);
    }

    @Test
    @DisplayName("Flyway: JPA 로 만든 기존 DB 는 baseline-on-migrate 면 V1 을 건너뛰고 데이터를 지킨다")
    void flywayKeepsExistingDatabase() {
        // 로컬 DB 와 같은 상황: Flyway 기록 없이 테이블과 데이터만 있다 (다른 테스트와 섞이지 않게 DB 를 따로 쓴다)
        DriverManagerDataSource existing = new DriverManagerDataSource(
                MYSQL.getJdbcUrl().replace("/" + MYSQL.getDatabaseName(), "/existing_db") + "?createDatabaseIfNotExist=true",
                "root", MYSQL.getPassword());
        JdbcTemplate existingJdbc = new JdbcTemplate(existing);
        DriverManagerDataSource shape = new DriverManagerDataSource(
                MYSQL.getJdbcUrl().replace("/" + MYSQL.getDatabaseName(), "/shape_db") + "?createDatabaseIfNotExist=true",
                "root", MYSQL.getPassword());
        Flyway.configure().dataSource(shape).target("44").load().migrate();
        existingJdbc.execute("create table tb_user like " + MYSQL.getDatabaseName() + ".tb_user");
        existingJdbc.execute("create table tb_user_privacy like " + MYSQL.getDatabaseName() + ".tb_user_privacy"); // V2 가 고치는 테이블
        existingJdbc.execute("alter table tb_user_privacy drop index idx_user_privacy_city_hash, drop column city_hash, drop index idx_user_privacy_name_hash, drop column name_hash"); // V29 가 추가하는 칸
        existingJdbc.execute("create table tb_user_profile like shape_db.tb_user_profile"); // V3 가 고치는 테이블
        existingJdbc.execute("create table tb_profile_image like shape_db.tb_profile_image"); // V41 이 고치는 테이블
        existingJdbc.execute("alter table tb_profile_image drop column id_photo_yn");
        existingJdbc.update("insert into tb_profile_image (user_id, imageUrl, isMain, sortOrder) values (101, 'old.jpg', 'Y', 1)");
        // V3 가 추가하는 칸·제약을 지워 V3 이전 모양으로 만든다 (LIKE 는 지금 모양을 복사하므로)
        existingJdbc.execute("alter table tb_user_profile drop index uk_user_profile_nickname, drop column nickname, drop column body_type,"
                + " drop column income_range, drop column marital_status, drop column has_children, drop column marriage_plan, drop column sibling_order,"
                + " drop column rejected_reason, drop column rejected_at, drop column selected_mode,"
                + " drop column friend_enabled_yn, drop column dating_enabled_yn,"
                + " drop column user_uuid, drop column account_status_code, drop column last_login_at, drop column joined_at, drop column withdrawn_at," // V42 가 추가하는 칸 (인덱스도 함께 지워진다)
                + " drop column report_count, drop column city, drop column city_hash, drop column district");
        existingJdbc.execute("alter table tb_user drop index uk_user_login_id, drop column login_id, drop column password_change_required_yn,"
                + " drop column suspended_reason, drop column suspended_at, drop column suspended_until, drop column purged_at, drop column birth_date, drop column gender, drop column signup_blocked_yn, drop column released_ci_hash, drop index idx_user_created_at, drop index idx_user_report_count"); // V6·V7·V8·V17·V27·V29 가 추가하는 칸, V13 이 추가하는 인덱스
        existingJdbc.update("insert into tb_user (email_hash, phone_number_hash, user_uuid, active_yn, location_agreed_yn, marketing_agreed_yn,"
                + " privacy_agreed_yn, terms_agreed_yn, login_provider, report_count, role_code, status_code)"
                + " values ('old-email', 'old-phone', 'old-uuid', 'Y', 'Y', 'N', 'Y', 'Y', 'LOCAL', 0, 'USER', 'NORMAL')");

        existingJdbc.update("insert into tb_user (email_hash, phone_number_hash, user_uuid, active_yn, location_agreed_yn, marketing_agreed_yn,"
                + " privacy_agreed_yn, terms_agreed_yn, login_provider, report_count, role_code, status_code)"
                + " values ('admin-email', 'admin-phone', 'admin-uuid', 'Y', 'Y', 'N', 'Y', 'Y', 'LOCAL', 0, 'ROLE_ADMIN', 'NORMAL')");

        // V11 직전에 관리자 인원 제한을 정해 둔 서버
        Flyway.configure().dataSource(existing).baselineOnMigrate(true).target("10").load().migrate();
        existingJdbc.update("update tb_admin_account_limit set max_admin = 15, max_manager = 5");
        // V24 직전에 이미 친구인 회원(3-7)과 친구가 아닌 회원(3-8)이 있는 서버
        Flyway.configure().dataSource(existing).target("23").load().migrate();
        existingJdbc.update("insert into tb_friend_request (requester_user_id, receiver_user_id, status_code, requested_at, accepted_at)"
                + " values (7, 3, 'ACCEPTED', '2026-12-20 10:00:00', '2026-12-21 10:00:00'), (3, 8, 'ENDED', '2026-12-20 10:00:00', '2026-12-21 10:00:00')");
        // V38 직전에 소개팅(FRIEND)·맞선·성별 기타 회원이 있는 서버
        Flyway.configure().dataSource(existing).target("37").load().migrate();
        existingJdbc.update("insert into tb_user_profile (user_id, height, gender, service_mode_code, selected_mode)"
                + " values (101, 170, 'M', 'FRIEND', 'FRIEND'), (102, 0, 'F', 'MATCH', null), (103, 165, 'O', 'FRIEND', null)");
        existingJdbc.update("insert into tb_user_notification (user_id, type_code, actor_user_id, notified_at)"
                + " values (7, 'FRIEND_ACCEPTED', 3, now()), (7, 'NEW_RECOMMENDATION', 3, now()), (7, 'SANCTIONED', null, now())");
        // V42 직전에 정지·탈퇴(개인정보 삭제)한 회원이 있는 서버
        Flyway.configure().dataSource(existing).target("41").load().migrate();
        existingJdbc.update("insert into tb_user (user_id, email_hash, phone_number_hash, user_uuid, active_yn, location_agreed_yn, marketing_agreed_yn,"
                + " privacy_agreed_yn, terms_agreed_yn, login_provider, report_count, role_code, status_code, created_at, last_login_at, withdrawn_at) values"
                + " (101, 'e1', 'p1', 'uuid-101', 'Y', 'Y', 'N', 'Y', 'Y', 'LOCAL', 3, 'ROLE_USER', 'SUSPENDED', '2026-12-01 10:00:00', '2026-12-20 10:00:00', null),"
                + " (102, 'e2', 'p2', 'uuid-102', 'N', 'Y', 'N', 'Y', 'Y', 'LOCAL', 0, 'ROLE_USER', 'WITHDRAWN', '2026-01-01 10:00:00', null, '2026-02-01 10:00:00'),"
                + " (103, 'e3', 'p3', 'uuid-103', 'Y', 'Y', 'N', 'Y', 'Y', 'LOCAL', 0, 'ROLE_USER', 'NORMAL', '2026-12-02 10:00:00', null, null)");
        existingJdbc.update("insert into tb_user_privacy (user_id, email, phoneNumber, name, city, city_hash, district)"
                + " values (101, 'e1', 'p1', 'n', 'enc-city', 'hash', 'enc-district'), (103, 'e3', 'p3', 'n', 'enc-city3', null, 'enc-district3')");
        Flyway.configure().dataSource(existing).target("44").load().migrate();

        assertThat(existingJdbc.queryForList("select concat_ws(' ', user_uuid, account_status_code, ifnull(date(last_login_at), '-'), date(joined_at), ifnull(date(withdrawn_at), '-'), report_count,"
                + " ifnull(city, '-'), ifnull(city_hash, '-'), ifnull(district, '-')) from tb_user_profile order by user_id", String.class)).as("지금 있는 회원의 계정 값이 옮겨진다").containsExactly(
                "uuid-101 SUSPENDED 2026-12-20 2026-12-01 - 3 enc-city hash enc-district",
                "uuid-102 WITHDRAWN - 2026-01-01 2026-02-01 0 - - -",
                "uuid-103 NORMAL - 2026-12-02 - 0 enc-city3 - enc-district3");

        assertThat(existingJdbc.queryForList("select concat(requester_user_id, '-', receiver_user_id, ' ', status_code, ' ', mode_code) from tb_friend_request order by friend_request_id", String.class))
                .as("이미 맺은 친구와 끝난 요청은 모두 소개팅/맞선으로 남는다").containsExactly("7-3 ACCEPTED DATING", "3-8 ENDED DATING");
        assertThat(existingJdbc.queryForList("select id_photo_yn from tb_profile_image", String.class)).as("이미 올린 사진은 증명사진이 아니다").containsExactly("N");
        assertThat(existingJdbc.queryForList("select mode_code from tb_chat_room", String.class)).containsExactly("DATING");
        assertThat(existingJdbc.queryForList("select concat(type_code, ' ', ifnull(mode_code, '-')) from tb_user_notification order by notification_id", String.class))
                .as("계정 알림은 모드가 없다").containsExactly("FRIEND_ACCEPTED DATING", "NEW_RECOMMENDATION DATING", "SANCTIONED -");
        assertThat(existingJdbc.queryForList("select concat_ws(' ', user_id, service_mode_code, ifnull(selected_mode, '-'), friend_enabled_yn, dating_enabled_yn)"
                + " from tb_user_profile order by user_id", String.class))
                .as("소개팅은 DATE 가 되고, 기존 회원은 소개팅/맞선만 켜진다. 둘 다 꺼진 회원은 친구찾기가 켜진다").containsExactly("101 DATE DATE N Y", "102 MATCH - N Y", "103 DATE - Y N");
        assertThat(existingJdbc.queryForList("select concat(user1_id, '-', user2_id, ' ', date(last_active_at)) from tb_chat_room", String.class))
                .as("이미 친구인 회원만 채팅방이 생긴다").containsExactly("3-7 2026-12-21");

        assertThat(existingJdbc.queryForList("select concat(user_id, ' ', gender) from tb_user where gender is not null order by user_id", String.class))
                .as("프로필의 성별이 계정에도 들어간다").containsExactly("101 M", "102 F", "103 O");
        assertThat(existingJdbc.queryForObject("select role_code from tb_user where user_uuid = 'admin-uuid'", String.class)).isEqualTo("ROLE_SYSTEM");
        assertThat(existingJdbc.queryForMap("select max_system, max_admin, max_manager, max_analyst from tb_admin_account_limit"))
                .containsExactlyInAnyOrderEntriesOf(Map.of("max_system", 10, "max_admin", 20, "max_manager", 5, "max_analyst", 10));

        assertThat(existingJdbc.queryForList("select concat(user_id, ' ', ifnull(height, '-')) from tb_user_profile order by user_id", String.class))
                .as("개인정보를 지우며 넣어 둔 키 0 은 비운다").containsExactly("101 170.00", "102 -", "103 165.00");
        assertThat(existingJdbc.queryForObject("select type from flyway_schema_history where version = '1'", String.class)).isEqualTo("BASELINE");
        assertThat(existingJdbc.queryForObject("select count(*) from tb_user", Integer.class)).isEqualTo(5);

        Flyway.configure().dataSource(existing).load().migrate(); // V45: 회원 표는 member 로 옮겼으므로 지운다
        assertThat(existingJdbc.queryForList("select table_name from information_schema.tables where table_schema = 'existing_db' and table_name in"
                + " ('tb_user_profile', 'tb_friend_request', 'tb_chat_room')", String.class)).isEmpty();
    }

    private void updateAccount(String sql, Object... args) {
        jdbc.update(sql, args);
    }

    /** Outbox 가 보낸 메시지 (토픽 + 내용) */
    private final List<String> sent = new CopyOnWriteArrayList<>();

    @BeforeEach
    void collectSent() {
        outboxMessageSender.behavior = message -> sent.add(message.topic() + message.payload());
    }

    @BeforeEach
    void cleanSessions() {
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
    }

    private record Result(int status, JsonNode body) {
        String code() {
            return body.path("error").path("code").asString("");
        }

        JsonNode token() {
            return body.path("data").path("tokenInfo");
        }
    }

    private Result post(String path, Object body, Map<String, String> headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("Accept-Language", "ko")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("body", body))));
        headers.forEach(request::header);
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
    }

    private Result signup(String email, String phone, String ci) throws Exception {
        return signup(signupBody(email, phone, ci));
    }

    private Result signup(Map<String, Object> body) throws Exception {
        return post("/v1/signup", body, Map.of("X-Device-Id", "signup-device"));
    }

    private Long userIdOf(String email) {
        return jdbc.queryForObject("select user_id from tb_user where email_hash = ?", Long.class, encryptionProvider.hashForSearch(email));
    }

    /** 가입마다 다른 닉네임 (닉네임은 중복될 수 없다) */
    private static final java.util.concurrent.atomic.AtomicInteger NICKNAME_SEQ = new java.util.concurrent.atomic.AtomicInteger();

    private static Map<String, Object> signupBody(String email, String phone, String ci) {
        Map<String, Object> body = new HashMap<>(Map.of(
                "email", email, "password", PASSWORD, "passwordConfirm", PASSWORD,
                "name", "홍길동", "phoneNumber", phone, "ci", ci, "city", "서울", "district", "강남구"));
        body.putAll(Map.of("birthDate", "1990-01-01", "gender", "M", "mbti", "ISTJ", "bloodType", "A+", "height", 175.5,
                "educationLevel", "UNIVERSITY", "elementarySchool", "가", "middleSchool", "나", "highSchool", "다"));
        body.putAll(Map.of("jobCategory", "OFFICE", "jobDetail", "개발", "religion", "NONE", "isSmoker", "N", "isDrinker", "N",
                "isTermsAgreed", "Y", "isPrivacyAgreed", "Y", "isLocationAgreed", "Y", "isMarketingAgreed", "N", "loginProvider", "DANBY"));
        body.putAll(Map.of("nickname", "nick" + NICKNAME_SEQ.incrementAndGet(), "bodyType", "MUSCULAR", "incomeRange", "FROM_70M_TO_100M",
                "maritalStatus", "SINGLE", "hasChildren", "N", "marriagePlan", "WITHIN_2Y", "siblingOrder", "THIRD_OR_LATER",
                "hobbies", List.of("TRAVEL", "MOVIE", "TRAVEL"),
                "introductions", List.of(Map.of("title", "주말", "content", "산책해요"), Map.of("title", "음식", "content", "한식 좋아요"))));
        return body;
    }

    /** 가입한다. 승인 절차가 없어 가입 직후 정상(NORMAL)이라 바로 로그인할 수 있다 */
    private void signupAndActivate(String email, String phone, String ci) throws Exception {
        Result result = signup(email, phone, ci);
        assertThat(result.status()).as("가입 응답: %s", result.body()).isEqualTo(200);
        // 새 계정은 승인 대기다. 승인한 것으로 만든다
        jdbc.update("update tb_user set status_code = 'NORMAL' where email_hash = ?", encryptionProvider.hashForSearch(email));
    }

    private Result login(String email, String device) throws Exception {
        return post("/v1/login", Map.of("email", email, "password", PASSWORD), Map.of("X-Device-Id", device));
    }

    /** 로그인한 회원 요청. 게이트웨이가 넣어 주는 회원 헤더를 직접 넣는다 */
    private Result asUser(String method, String path, Object body, Long userId, String userUuid, Map<String, String> headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("Accept-Language", "ko")
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("body", body))));
        headers.forEach(request::header);
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
    }

    private Result refresh(String refreshToken) throws Exception {
        return post("/v1/token/refresh", Map.of("refreshToken", refreshToken), Map.of());
    }

    @Test
    @DisplayName("가입 → 로그인 → 토큰 재발급 → 로그아웃이 이어지고, 로그아웃한 토큰은 다시 쓸 수 없다")
    void fullFlow() throws Exception {
        signupAndActivate("flow@example.com", "01011110001", "ci-flow");

        Result login = login("flow@example.com", "phone");
        assertThat(login.status()).as("로그인 응답: %s", login.body().path("error")).isEqualTo(200);
        assertThat(login.body().path("data").path("name").asString()).isEqualTo("홍길동"); // 암호화해 저장한 이름을 복호화
        assertThat(login.body().path("data").path("gender").asString()).as("성별은 예시 프로필에서 오고, 요청과 같은 코드 값으로 나간다").isEqualTo("M");

        Result refreshed = refresh(login.token().path("refreshToken").asString());
        assertThat(refreshed.status()).isEqualTo(200);
        String newRefreshToken = refreshed.token().path("refreshToken").asString();
        assertThat(refreshed.token().path("accessToken").asString()).isNotEmpty();

        assertThat(post("/v1/logout", Map.of("refreshToken", newRefreshToken), Map.of()).status()).isEqualTo(200);
        Result afterLogout = refresh(newRefreshToken);
        assertThat(afterLogout.status()).isEqualTo(401);
        assertThat(afterLogout.code()).startsWith("AUTH-401");
    }

    @Test
    @DisplayName("회원 코드는 DB에 Enum 이름이나 순번이 아니라 코드 값으로 저장한다")
    void storesCodeValues() throws Exception {
        signupAndActivate("code@example.com", "01011110009", "ci-code");

        assertThat(jdbc.queryForMap("select * from tb_user order by user_id desc limit 1").values())
                .as("프론트가 loginProvider로 무엇을 보내도(DANBY) 이메일 가입은 LOCAL").contains("LOCAL", "NORMAL").doesNotContain("DANBY");
    }

    @Test
    @DisplayName("관리자는 CI 없이 여러 명 만들 수 있고, 같은 CI로 두 번 가입하는 것은 막는다")
    void ciIsOptionalButUnique() throws Exception {
        for (String name : List.of("admin1", "admin2")) {
            userRepository.save(UserEntity.createAdminUser(name, name, "encoded", UserRoleCode.ADMIN));
        }
        assertThat(jdbc.queryForObject("select count(*) from tb_user where ci_hash is null and user_uuid in ('admin1', 'admin2')", Integer.class)).isEqualTo(2);

        signupAndActivate("ci1@example.com", "01011110012", "ci-same");
        assertThat(signup("ci2@example.com", "01011110013", "ci-same").status()).isEqualTo(409);
    }

    @Test
    @DisplayName("이메일은 DB에 원문이 아니라 암호화해 저장하고, 마지막 로그인 시각을 기록한다")
    void storesEncrypted() throws Exception {
        signupAndActivate("secret@example.com", "01011110002", "ci-secret");
        assertThat(login("secret@example.com", "phone").status()).isEqualTo(200);

        Map<String, Object> privacy = jdbc.queryForMap("select * from tb_user_privacy order by user_id desc limit 1");
        assertThat(privacy.values()).map(String::valueOf)
                .noneMatch(value -> value.contains("secret@example.com") || value.contains("01011110002") || value.contains("홍길동"));
        assertThat(jdbc.queryForObject("select count(*) from tb_user where last_login_at is not null", Integer.class)).isPositive();
    }

    @Test
    @DisplayName("같은 이메일로 두 번 가입할 수 없다")
    void rejectsDuplicateEmail() throws Exception {
        signupAndActivate("dup@example.com", "01011110003", "ci-dup-1");

        Result duplicate = signup("dup@example.com", "01011110004", "ci-dup-2");

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.code()).startsWith("AUTH-409");
    }

    @Test
    @DisplayName("Kafka 전송이 실패해도 가입은 되고, 이벤트는 암호화된 채 남아 있다가 다시 보내진다. 중복 가입이면 보내지 않는다")
    void registeredEventSurvivesSendFailure() throws Exception {
        AtomicInteger failures = new AtomicInteger();
        BlockingQueue<Integer> savedUsers = new LinkedBlockingQueue<>();
        List<String> storedPayloads = new CopyOnWriteArrayList<>();
        outboxMessageSender.behavior = message -> {
            if (!message.payload().contains("event@example.com")) {
                return; // 다른 테스트의 가입 이벤트
            }
            if (failures.getAndIncrement() == 0) {
                storedPayloads.add(jdbc.queryForObject("select payload from tb_outbox_event where id = ?", String.class, message.id()));
                throw new IllegalStateException("Kafka 꺼짐");
            }
            // 보내는 순간 다른 DB 연결에서도 회원이 보여야 저장이 확정된 것이다
            String uuid = JSON.readTree(message.payload()).path("payload").path("userUuid").asString();
            assertThat(message.topic()).isEqualTo("nova.user.registration.v1");
            savedUsers.add(jdbc.queryForObject("select count(*) from tb_user where user_uuid = ?", Integer.class, uuid));
        };

        assertThat(signup("event@example.com", "01011110007", "ci-event").status()).isEqualTo(200);

        assertThat(savedUsers.poll(15, TimeUnit.SECONDS)).isEqualTo(1);
        assertThat(failures).hasValue(2);
        assertThat(storedPayloads).hasSize(1).noneMatch(payload -> payload.contains("event@example.com"));

        assertThat(signup("event@example.com", "01011110008", "ci-event-2").status()).isEqualTo(409);
        assertThat(savedUsers.poll(2, TimeUnit.SECONDS)).isNull();
    }

    @Test
    @DisplayName("상태 이력: 가입·승인·정지·해제가 차례로 남고, 상태가 그대로면 남지 않는다")
    void statusHistory() throws Exception {
        assertThat(signup("history@example.com", "01011110077", "ci-history").status()).isEqualTo(200);
        Long userId = jdbc.queryForObject("select user_id from tb_user order by user_id desc limit 1", Long.class);
        memberAccountService.approveRegistration(userId);
        memberAccountService.suspend(userId, "욕설 신고", java.time.LocalDateTime.now(), null);
        memberAccountService.resume(userId);
        memberAccountService.resume(userId);

        assertThat(jdbc.queryForList("select concat(coalesce(from_status, '-'), '>', to_status) from tb_user_status_history where user_id = ? order by history_id", String.class, userId))
                .hasSize(4);
        assertThat(jdbc.queryForList("select reason from tb_user_status_history where user_id = ? and reason is not null", String.class, userId))
                .containsExactly("욕설 신고");
    }

    @Test
    @DisplayName("접속 기록: 로그인하면 기기·IP 와 함께 남고, 날짜별로 모은다. 틀린 비밀번호는 남지 않는다")
    void loginHistory() throws Exception {
        signupAndActivate("access@example.com", "01011110078", "ci-access");
        Long userId = jdbc.queryForObject("select user_id from tb_user order by user_id desc limit 1", Long.class);
        jdbc.update("delete from tb_user_login_history where user_id = ?", userId);
        Map<String, String> headers = Map.of("X-Device-Id", "phone", "X-Device-Type", "ANDROID", "X-Client-IP", "203.0.113.7");
        post("/v1/login", Map.of("email", "access@example.com", "password", "Wrong1234!@"), headers);
        for (int i = 0; i < 2; i++) {
            assertThat(post("/v1/login", Map.of("email", "access@example.com", "password", PASSWORD), headers).status()).isEqualTo(200);
        }

        assertThat(jdbc.queryForList("select concat(device_type, ' ', ip_address) from tb_user_login_history where user_id = ?", String.class, userId))
                .containsExactly("ANDROID 203.0.113.7", "ANDROID 203.0.113.7");
        var days = localAccountClient.getAccessDays(userId, 0, 5);
        assertThat(days.totalDays()).isEqualTo(1);
        assertThat(days.days().get(0).count()).isEqualTo(2);
        assertThat(localAccountClient.getAccessLogs(userId, days.days().get(0).date()).logs()).hasSize(2);

        memberAccountService.purge(userId, java.time.LocalDateTime.now()); // 탈퇴 개인정보를 지울 때 접속 기록(IP)도 지운다
        assertThat(jdbc.queryForObject("select count(*) from tb_user_login_history where user_id = ?", Integer.class, userId)).isZero();
    }

    @Test
    @DisplayName("비밀번호가 틀리면 로그인할 수 없다")
    void rejectsWrongPassword() throws Exception {
        signupAndActivate("wrong@example.com", "01011110005", "ci-wrong");

        Result result = post("/v1/login", Map.of("email", "wrong@example.com", "password", "Other1234!@"), Map.of("X-Device-Id", "phone"));

        assertThat(result.status()).isEqualTo(400);
        assertThat(result.code()).isEqualTo("AUTH-400-03");
    }

    @Test
    @DisplayName("비밀번호를 5번 틀리면 15분 잠기고, 잠긴 동안은 맞는 비밀번호도 423이다")
    void locksAfterFiveFailures() throws Exception {
        signupAndActivate("lock@example.com", "01011110051", "ci-lock");
        Map<String, String> wrong = Map.of("email", "lock@example.com", "password", "Other1234!@");

        for (int i = 1; i <= 5; i++) {
            Result result = post("/v1/login", wrong, Map.of("X-Device-Id", "phone"));
            assertThat(result.code()).as("%d번째 실패", i).isEqualTo("AUTH-400-03");
        }

        Result locked = login("lock@example.com", "phone");
        assertThat(locked.status()).isEqualTo(423);
        assertThat(locked.code()).isEqualTo("AUTH-423-01");

        var lockKeys = redis.keys("auth:login:lock:*");
        assertThat(lockKeys).hasSize(1);
        assertThat(lockKeys.iterator().next()).as("Redis 키에 이메일 원문을 쓰지 않는다").doesNotContain("lock@example.com");
        assertThat(redis.getExpire(lockKeys.iterator().next())).isBetween(800L, 900L);

        redis.delete(lockKeys);
        assertThat(login("lock@example.com", "phone").status()).as("잠금이 풀리면 다시 로그인된다").isEqualTo(200);
    }

    @Test
    @DisplayName("로그인에 성공하면 실패 횟수가 0으로 돌아간다")
    void successResetsFailures() throws Exception {
        signupAndActivate("reset@example.com", "01011110052", "ci-reset");
        Map<String, String> wrong = Map.of("email", "reset@example.com", "password", "Other1234!@");

        for (int i = 0; i < 4; i++) {
            post("/v1/login", wrong, Map.of("X-Device-Id", "phone"));
        }
        assertThat(login("reset@example.com", "phone").status()).isEqualTo(200);
        for (int i = 0; i < 4; i++) {
            post("/v1/login", wrong, Map.of("X-Device-Id", "phone"));
        }

        assertThat(login("reset@example.com", "phone").status()).isEqualTo(200);
    }

    @Test
    @DisplayName("없는 이메일도 5번 틀리면 잠긴다 (잠김 응답으로 가입 여부를 알 수 없게)")
    void unknownEmailIsLockedToo() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(login("nobody@example.com", "phone").code()).isEqualTo("AUTH-400-03");
        }

        assertThat(login("nobody@example.com", "phone").status()).isEqualTo(423);
    }

    @Test
    @DisplayName("비밀번호 찾기: 잠긴 계정도 메일의 번호로 새 비밀번호를 정하면 풀리고, 예전 토큰은 끊기며, 번호는 한 번만 쓸 수 있다")
    void resetPassword() throws Exception {
        String email = "forgot@example.com";
        signupAndActivate(email, "01011110060", "ci-forgot");
        String oldRefresh = login(email, "phone").token().path("refreshToken").asString();
        for (int i = 0; i < 5; i++) {
            post("/v1/login", Map.of("email", email, "password", "Wrong1234!@"), Map.of("X-Device-Id", "phone"));
        }
        assertThat(login(email, "phone").status()).as("잠김").isEqualTo(423);

        assertThat(post("/v1/password/reset/code", Map.of("email", email), Map.of()).status()).isEqualTo(200);
        assertThat(post("/v1/password/reset/code", Map.of("email", email), Map.of()).code()).as("60초 안에 다시 요청").isEqualTo("AUTH-429-01");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(emailEventProducer).send(eq(email), eq(AuthEmail.PASSWORD_RESET_CODE), variables.capture());
        String code = variables.getValue().get("code").toString();

        String wrongCode = code.equals("000000") ? "000001" : "000000";
        assertThat(resetPassword(email, wrongCode, "NewPass1234!@").code()).isEqualTo("AUTH-400-04");
        assertThat(resetPassword(email, code, PASSWORD).code()).as("예전 비밀번호").isEqualTo("AUTH-400-07");
        assertThat(resetPassword(email, code, "NewPass1234!@").status()).isEqualTo(200);
        assertThat(resetPassword(email, code, "Another1234!@").code()).as("쓴 번호").isEqualTo("AUTH-400-05");

        assertThat(refresh(oldRefresh).status()).as("예전 토큰").isEqualTo(401);
        assertThat(login(email, "phone").code()).as("예전 비밀번호").isEqualTo("AUTH-400-03");
        assertThat(post("/v1/login", Map.of("email", email, "password", "NewPass1234!@"), Map.of("X-Device-Id", "phone")).status()).isEqualTo(200);
    }

    @Autowired
    UserAuthService userAuthService;

    @Autowired
    EmailVerificationService emailVerificationService;

    @Autowired
    SignupLimitService signupLimitService;

    @Autowired
    EncryptionProvider encryptionProvider;

    @Test
    @DisplayName("가입 이메일 인증: 메일의 번호로 확인증을 받고, 그 이메일에만 쓸 수 있다. 가입한 이메일로는 번호를 받을 수 없다")
    void verifiesSignupEmail() throws Exception {
        String email = "verify@example.com";
        assertThat(post("/v1/signup/email/code", Map.of("email", email), Map.of()).status()).isEqualTo(200);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> variables = ArgumentCaptor.forClass(Map.class);
        verify(emailEventProducer).send(eq(email), eq(MemberEmail.VERIFY_CODE), variables.capture());
        String code = variables.getValue().get("code").toString();

        Result verified = post("/v1/signup/email/verify", Map.of("email", email, "code", code), Map.of());
        assertThat(verified.status()).as("확인 응답: %s", verified.body()).isEqualTo(200);
        String ticket = verified.body().path("data").path("emailVerificationToken").asString();
        assertThat(ticket).isNotBlank();

        // 이 서버는 기본값(꺼짐)으로 떠 있으므로, 켠 상태의 검사는 진짜 Redis 에 연결한 서비스를 따로 만들어 확인한다
        SignupEmailService required = new SignupEmailService(userAuthService, signupLimitService, emailVerificationService, emailEventProducer,
                encryptionProvider, new MemberSignupProperties(true));
        required.checkVerified(email, ticket);
        assertThatThrownBy(() -> required.checkVerified("other@example.com", ticket)).isInstanceOf(EmailNotVerifiedException.class);
        required.complete(email);
        assertThatThrownBy(() -> required.checkVerified(email, ticket)).isInstanceOf(EmailNotVerifiedException.class);

        signupAndActivate(email, "01011110061", "ci-verify");
        assertThat(post("/v1/signup/email/code", Map.of("email", email), Map.of()).code()).as("이미 가입한 이메일").isEqualTo("AUTH-409-01");
    }

    @Test
    @DisplayName("가입 인원 제한: 남은 한 자리에 여럿이 동시에 가입해도 한 명만 되고, 탈퇴하면 자리가 난다")
    void signupQuotaIsNotExceededByConcurrentSignups() throws Exception {
        Map<String, String> admin = Map.of("X-User-Role", "ROLE_SYSTEM");
        assertThat(asUser("GET", "/v1/admin/signup-limit", null, 1L, "admin", Map.of("X-User-Role", "ROLE_ADMIN")).status())
                .as("시스템 메뉴는 최고관리자만").isEqualTo(403);
        try {
            Result before = asUser("GET", "/v1/admin/signup-limit", null, 1L, "admin", admin);
            assertThat(before.status()).as("조회 응답: %s", before.body()).isEqualTo(200);
            assertThat(before.body().path("data").path("maxMale").isNumber()).as("처음에는 제한 없음").isFalse();
            long males = before.body().path("data").path("currentMale").asLong();

            Map<String, Object> limit = Map.of("maxMale", males + 1);
            assertThat(asUser("PUT", "/v1/admin/signup-limit", limit, 1L, "admin", Map.of("X-User-Role", "ROLE_USER")).status())
                    .as("일반 회원은 바꿀 수 없음").isEqualTo(403);
            assertThat(asUser("PUT", "/v1/admin/signup-limit", limit, 1L, "admin", admin).status()).isEqualTo(200);

            int people = 5;
            List<Result> results = new java.util.ArrayList<>();
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(people)) {
                List<java.util.concurrent.Callable<Result>> signups = new java.util.ArrayList<>();
                for (int i = 0; i < people; i++) {
                    String no = String.valueOf(i);
                    signups.add(() -> signup("quota" + no + "@example.com", "0101111007" + no, "ci-quota-" + no));
                }
                for (var future : pool.invokeAll(signups)) {
                    results.add(future.get());
                }
            }
            assertThat(results).filteredOn(result -> result.status() == 200).as("가입 성공").hasSize(1);
            assertThat(results).filteredOn(result -> result.status() != 200).extracting(Result::code).containsOnly("AUTH-409-05");
            int accounts = 0;
            for (int i = 0; i < people; i++) {
                accounts += jdbc.queryForObject("select count(*) from tb_user where email_hash = ?", Integer.class, encryptionProvider.hashForSearch("quota" + i + "@example.com"));
            }
            assertThat(accounts).as("거절된 가입은 계정도 남지 않음").isEqualTo(1);

            Result availability = asUser("GET", "/v1/signup/availability", null, 1L, "admin", Map.of());
            assertThat(availability.body().path("data").path("maleAvailable").asBoolean(true)).isFalse();
            assertThat(availability.body().path("data").path("femaleAvailable").asBoolean(false)).isTrue();

            updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_id = (select user_id from (select max(user_id) as user_id from tb_user where login_id is null) latest)");
            signupAndActivate("quota-next@example.com", "01011110079", "ci-quota-next");
        } finally {
            jdbc.update("update tb_signup_limit set max_male = null, max_female = null, max_daily = null");
        }
    }

    @Test
    @DisplayName("가입 인원 제한: 오늘 가입한 사람 수가 하루 제한에 닿으면 AUTH-409-06 (탈퇴한 사람도 셈)")
    void dailySignupLimit() throws Exception {
        signupAndActivate("daily1@example.com", "01011110081", "ci-daily-1");
        long today = signupLimitService.getLimit().todayCount();
        assertThat(today).isPositive();
        try {
            jdbc.update("update tb_signup_limit set max_daily = ?", today);
            assertThat(signup("daily2@example.com", "01011110082", "ci-daily-2").code()).isEqualTo("AUTH-409-06");

            updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_id = (select user_id from (select max(user_id) as user_id from tb_user where login_id is null) latest)");
            assertThat(signup("daily2@example.com", "01011110082", "ci-daily-2").code()).as("탈퇴해도 자리가 나지 않음").isEqualTo("AUTH-409-06");
        } finally {
            jdbc.update("update tb_signup_limit set max_daily = null");
        }
    }

    @Test
    @DisplayName("비밀번호 찾기: 없는 이메일과 (이메일로 가입한) 관리자도 같은 200 이지만 메일은 보내지 않는다")
    void resetPasswordDoesNotRevealAccount() throws Exception {
        assertThat(post("/v1/password/reset/code", Map.of("email", "nobody@example.com"), Map.of()).status()).isEqualTo(200);
        signupAndActivate("manager@example.com", "01011110059", "ci-manager");
        updateAccount("update tb_user set role_code = 'ROLE_MANAGER' where user_id = (select user_id from (select max(user_id) as user_id from tb_user where login_id is null) latest)");
        assertThat(post("/v1/password/reset/code", Map.of("email", "manager@example.com"), Map.of()).status()).isEqualTo(200);

        verify(emailEventProducer, never()).send(any(), any(), any());
        updateAccount("update tb_user set role_code = 'ROLE_USER' where role_code = 'ROLE_MANAGER' and login_id is null"); // 관리자 계정은 아이디가 있다
    }

    private Result resetPassword(String email, String code, String newPassword) throws Exception {
        return post("/v1/password/reset", Map.of("email", email, "code", code,
                "newPassword", newPassword, "newPasswordConfirm", newPassword), Map.of());
    }

    @Test
    @DisplayName("비밀번호를 바꾸면 예전 비밀번호로는 로그인할 수 없고, 다른 기기 토큰은 끊기며, 이 기기는 새 토큰을 받는다")
    void changePassword() throws Exception {
        signupAndActivate("pw@example.com", "01011110054", "ci-pw");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
        String tabletRefresh = login("pw@example.com", "tablet").token().path("refreshToken").asString();

        Result wrong = asUser("PUT", "/v1/members/me/password",
                Map.of("currentPassword", "Wrong1234!@", "newPassword", "NewPass1234!@", "newPasswordConfirm", "NewPass1234!@"),
                userId, uuid, Map.of("X-Device-Id", "phone"));
        assertThat(wrong.code()).isEqualTo("AUTH-400-06");

        Result changed = asUser("PUT", "/v1/members/me/password",
                Map.of("currentPassword", PASSWORD, "newPassword", "NewPass1234!@", "newPasswordConfirm", "NewPass1234!@"),
                userId, uuid, Map.of("X-Device-Id", "phone"));
        assertThat(changed.status()).as("변경 응답: %s", changed.body()).isEqualTo(200);
        String phoneRefresh = changed.body().path("data").path("tokenInfo").path("refreshToken").asString();

        assertThat(refresh(tabletRefresh).status()).as("다른 기기 세션은 끊긴다").isEqualTo(401);
        assertThat(refresh(phoneRefresh).status()).as("이 기기는 새 토큰으로 이어 간다").isEqualTo(200);
        assertThat(login("pw@example.com", "phone").code()).as("예전 비밀번호").isEqualTo("AUTH-400-03");
        assertThat(post("/v1/login", Map.of("email", "pw@example.com", "password", "NewPass1234!@"), Map.of("X-Device-Id", "phone")).status())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("탈퇴하면 데이터는 남고 모든 기기가 로그아웃되며, 로그인은 410, 30일 안에 같은 정보로 가입하면 403이다")
    void withdraw() throws Exception {
        signupAndActivate("bye@example.com", "01011110055", "ci-bye");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
        String tabletRefresh = login("bye@example.com", "tablet").token().path("refreshToken").asString();

        assertThat(asUser("POST", "/v1/members/me/withdraw", Map.of("password", "Wrong1234!@"), userId, uuid, Map.of()).code())
                .isEqualTo("AUTH-400-06");
        Result result = asUser("POST", "/v1/members/me/withdraw", Map.of("password", PASSWORD, "reason", "좋은 인연"), userId, uuid, Map.of());
        assertThat(result.status()).as("탈퇴 응답: %s", result.body()).isEqualTo(200);

        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId)).isEqualTo("WITHDRAWN");
        assertThat(jdbc.queryForObject("select withdrawn_at is not null from tb_user where user_id = ?", Boolean.class, userId)).isTrue();
        assertThat(jdbc.queryForObject("select count(*) from tb_user_privacy where user_id = ?", Integer.class, userId)).as("데이터 유지").isEqualTo(1);
        assertThat(refresh(tabletRefresh).status()).as("모든 기기 로그아웃").isEqualTo(401);

        Result relogin = login("bye@example.com", "phone");
        assertThat(relogin.status()).isEqualTo(410);
        assertThat(relogin.code()).isEqualTo("AUTH-410-01");
        assertThat(post("/v1/login", Map.of("email", "bye@example.com", "password", "Wrong1234!@"), Map.of("X-Device-Id", "phone")).code())
                .as("비밀번호가 틀리면 탈퇴 여부를 알려 주지 않는다").isEqualTo("AUTH-400-03");

        Result rejoin = signup("bye@example.com", "01011110055", "ci-bye");
        assertThat(rejoin.status()).isEqualTo(403);
        assertThat(rejoin.code()).as("기간이 지나면 가입할 수 있으면 날짜를 알려 준다").isEqualTo("AUTH-403-10");
    }

    @Test
    @DisplayName("재가입 허용 기간(30일)이 지나면 같은 이메일·휴대폰·CI로 다시 가입되고, 예전 계정은 정보만 풀린 채 남는다")
    void rejoinAfterPeriod() throws Exception {
        signupAndActivate("again@example.com", "01011110056", "ci-again");
        Long oldId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        String oldUuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, oldId);
        assertThat(asUser("POST", "/v1/members/me/withdraw", Map.of("password", PASSWORD), oldId, oldUuid, Map.of()).status()).isEqualTo(200);
        updateAccount("update tb_user set withdrawn_at = date_sub(now(6), interval 31 day) where user_id = ?", oldId);

        Result rejoin = signup("again@example.com", "01011110056", "ci-again");

        assertThat(rejoin.status()).as("재가입 응답: %s", rejoin.body()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from tb_user where user_id <> ? and status_code = 'PENDING' and user_id > ?",
                Integer.class, oldId, oldId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select email_hash from tb_user where user_id = ?", String.class, oldId)).isEqualTo("released:" + oldUuid);
        assertThat(jdbc.queryForObject("select ci_hash from tb_user where user_id = ?", String.class, oldId)).isNull();
        Long newId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        assertThat(userRepository.findPastAccounts(newId)).extracting(com.nova.anonymousplanet.auth.entity.UserEntity::getId).containsExactly(oldId);
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, oldId)).isEqualTo("WITHDRAWN");
        assertThat(login("again@example.com", "phone").status()).as("새 계정으로 로그인").isEqualTo(200);
    }

    @Test
    @DisplayName("이미 가입한 휴대폰 번호로 다른 이메일 가입은 409(AUTH-409-02)")
    void rejectsDuplicatePhone() throws Exception {
        signupAndActivate("phone1@example.com", "01011110057", "ci-phone-1");

        Result result = signup("phone2@example.com", "01011110057", "ci-phone-2");

        assertThat(result.status()).isEqualTo(409);
        assertThat(result.code()).isEqualTo("AUTH-409-02");
    }

    @Test
    @DisplayName("서버가 켜질 때 첫 관리자가 만들어지고, 관리자 로그인만 되며, 마지막 관리자는 탈퇴할 수 없다")
    void initialAdmin() throws Exception {
        // 다른 테스트가 같은 DB에 만든 관리자(admin1, admin2)는 목록에서 빠지게 한다
        String first = "role_code = 'ROLE_SYSTEM' and login_id = 'planet01'";
        updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_uuid in ('admin1', 'admin2')");
        assertThat(jdbc.queryForObject("select count(*) from tb_user where " + first + " and password <> ?", Integer.class, ADMIN_PASSWORD))
                .as("첫 관리자 한 명, 비밀번호는 인코딩해서 저장").isEqualTo(1);

        Result adminLogin = post("/v1/login/admin", Map.of("loginId", "PLANET01", "password", ADMIN_PASSWORD), Map.of("X-Device-Id", "admin-pc"));
        assertThat(adminLogin.status()).as("관리자 로그인 응답: %s", adminLogin.body()).isEqualTo(200);
        assertThat(post("/v1/login/admin", Map.of("loginId", "nobody01", "password", ADMIN_PASSWORD), Map.of("X-Device-Id", "admin-pc")).code())
                .as("없는 아이디").isEqualTo("AUTH-400-03");

        signupAndActivate("plain@example.com", "01011110058", "ci-plain");
        assertThat(post("/v1/login/admin", Map.of("loginId", "plain@example.com", "password", PASSWORD), Map.of("X-Device-Id", "phone")).status())
                .as("이메일로는 관리자 로그인 불가").isEqualTo(400);

        Long adminId = jdbc.queryForObject("select user_id from tb_user where " + first, Long.class);
        String adminUuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, adminId);
        Result withdraw = asUser("POST", "/v1/admin/me/withdraw", Map.of("password", ADMIN_PASSWORD), adminId, adminUuid,
                Map.of("X-User-Role", "ROLE_SYSTEM"));
        assertThat(withdraw.status()).as("마지막 관리자 탈퇴: %s", withdraw.body()).isEqualTo(409);
        assertThat(withdraw.code()).isEqualTo("AUTH-409-04");

        Result mine = asUser("GET", "/v1/admin/users/" + adminUuid + "/sessions", null, adminId, adminUuid, Map.of("X-User-Role", "ROLE_SYSTEM"));
        assertThat(mine.status()).as("관리자 API 접근").isEqualTo(200);

        // 슈퍼관리자가 매니저를 추가하면, 매니저는 받은 초기 비밀번호를 바꿔야 로그인되고, 다른 관리자를 추가할 수는 없다
        Map<String, String> newManager = Map.of("loginId", "Planet02", "name", "김매니저", "role", "ROLE_MANAGER");
        Result created = asUser("POST", "/v1/admin/accounts", newManager, adminId, adminUuid, Map.of("X-User-Role", "ROLE_SYSTEM"));
        assertThat(created.status()).isEqualTo(200);
        String initialPassword = created.body().path("data").path("initialPassword").asString("");
        Map<String, String> managerPc = Map.of("X-Device-Id", "manager-pc");
        String newPassword = "Manager1234!";
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", initialPassword), managerPc).code())
                .as("초기 비밀번호로는 로그인 불가").isEqualTo("AUTH-403-05");
        Result changed = post("/v1/login/admin/password", Map.of("loginId", "planet02", "currentPassword", initialPassword,
                "newPassword", newPassword, "newPasswordConfirm", newPassword), managerPc);
        assertThat(changed.status()).as("비밀번호 변경 후 로그인: %s", changed.code()).isEqualTo(200);
        assertThat(changed.token().isMissingNode()).isFalse();
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", newPassword), managerPc).status()).isEqualTo(200);

        // 초기화하면 바꾼 비밀번호는 못 쓰고, 새 초기 비밀번호도 다시 바꿔야 한다
        Result reset = asUser("POST", "/v1/admin/accounts/planet02/password/reset", Map.of(), adminId, adminUuid, Map.of("X-User-Role", "ROLE_SYSTEM"));
        assertThat(reset.status()).isEqualTo(200);
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", newPassword), managerPc).code()).isEqualTo("AUTH-400-03");
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", reset.body().path("data").path("initialPassword").asString("")), managerPc).code())
                .isEqualTo("AUTH-403-05");
        assertThat(asUser("POST", "/v1/admin/accounts", newManager, adminId, adminUuid, Map.of("X-User-Role", "ROLE_SYSTEM")).code())
                .as("같은 아이디").isEqualTo("AUTH-409-07");
        assertThat(asUser("POST", "/v1/admin/accounts", newManager, adminId, adminUuid, Map.of("X-User-Role", "ROLE_MANAGER")).status())
                .as("매니저는 추가 불가").isEqualTo(403);

        // 사용 중지하면 로그인이 막히고 세션이 끊기며, 다시 사용하면 쓰던 비밀번호로 로그인된다
        Map<String, String> asAdmin = Map.of("X-User-Role", "ROLE_SYSTEM");
        String resetPassword = reset.body().path("data").path("initialPassword").asString("");
        Result managerLogin = post("/v1/login/admin/password", Map.of("loginId", "planet02", "currentPassword", resetPassword,
                "newPassword", newPassword, "newPasswordConfirm", newPassword), managerPc);
        assertThat(managerLogin.status()).isEqualTo(200);
        assertThat(asUser("POST", "/v1/admin/accounts/planet02/suspend", null, adminId, adminUuid, asAdmin).status()).isEqualTo(200);
        assertThat(refresh(managerLogin.token().path("refreshToken").asString()).status()).as("열려 있던 세션").isEqualTo(401);
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", newPassword), managerPc).code()).isEqualTo("AUTH-400-03");

        Result accounts = asUser("GET", "/v1/admin/accounts", null, adminId, adminUuid, asAdmin);
        assertThat(accounts.status()).isEqualTo(200);
        // 다른 테스트가 만든 관리자도 목록에 있을 수 있으므로 개수 대신 아이디·uuid 로 찾아 본다
        Map<String, JsonNode> byUuid = new java.util.HashMap<>();
        accounts.body().path("data").forEach(account -> byUuid.put(account.path("userUuid").asString(), account));
        assertThat(byUuid).as("탈퇴한 관리자는 뺀다").containsKey(adminUuid).doesNotContainKeys("admin1", "admin2");
        assertThat(byUuid.get(adminUuid).path("loginId").asString()).isEqualTo("planet01");
        JsonNode manager = byUuid.get(created.body().path("data").path("userUuid").asString());
        assertThat(manager.path("name").asString()).isEqualTo("김매니저");
        assertThat(manager.path("status").asString()).isEqualTo("SUSPENDED");

        assertThat(asUser("POST", "/v1/admin/accounts/planet02/resume", null, adminId, adminUuid, asAdmin).status()).isEqualTo(200);
        assertThat(post("/v1/login/admin", Map.of("loginId", "planet02", "password", newPassword), managerPc).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("가입 나이: 만 19세 미만과 50세 이상은 403 이고 계정이 생기지 않는다")
    void signupAge() throws Exception {
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        Integer before = jdbc.queryForObject("select count(*) from tb_user", Integer.class);
        for (java.time.LocalDate birthDate : List.of(today.minusYears(19).plusDays(1), today.minusYears(50))) {
            Map<String, Object> body = signupBody("age@example.com", "01011110701", "ci-age");
            body.put("birthDate", birthDate.toString());
            Result result = post("/v1/signup", body, Map.of("X-Device-Id", "d"));
            assertThat(result.status()).as("응답: %s", result.body()).isEqualTo(403);
            assertThat(result.code()).isEqualTo("AUTH-403-09");
            assertThat(result.body().toString()).contains("만 19세부터 49세까지");
        }
        assertThat(jdbc.queryForObject("select count(*) from tb_user", Integer.class)).isEqualTo(before);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private String uuidOf(Long userId) {
        return jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
    }

    @Test
    @DisplayName("관리자 인원 제한: 동시에 추가해도 넘지 않고, 중지하면 자리가 나며, 자리가 차면 다시 사용할 수 없다")
    void adminAccountLimit() throws Exception {
        String path = "/v1/admin/account-limit";
        try {
            assertThat(asManager("GET", path, null).status()).as("매니저는 볼 수 없음").isEqualTo(403);
            int current = asSuper("GET", path, null).body().path("data").path("currentManager").asInt(-1);
            assertThat(asSuper("PUT", path, Map.of("maxSystem", 10, "maxManager", current + 1)).body().path("data").path("maxManager").asInt(-1)).isEqualTo(current + 1);

            List<java.util.concurrent.Callable<Result>> adds = new java.util.ArrayList<>();
            for (int i = 1; i <= 4; i++) {
                Map<String, String> body = Map.of("loginId", "limit0" + i, "name", "매니저", "role", "ROLE_MANAGER");
                adds.add(() -> asSuper("POST", "/v1/admin/accounts", body));
            }
            List<Result> results = new java.util.ArrayList<>();
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
                for (var added : pool.invokeAll(adds)) {
                    results.add(added.get());
                }
            }
            assertThat(results).filteredOn(result -> result.status() == 200).as("한 자리에 네 명이 동시에").hasSize(1);
            assertThat(results).filteredOn(result -> result.status() != 200).extracting(Result::code).containsOnly("AUTH-409-08");

            String first = results.stream().filter(result -> result.status() == 200).findFirst().orElseThrow()
                    .body().path("data").path("loginId").asString();
            assertThat(asSuper("POST", "/v1/admin/accounts/" + first + "/suspend", null).status()).isEqualTo(200);
            assertThat(asSuper("POST", "/v1/admin/accounts", Map.of("loginId", "limit09", "name", "매니저", "role", "ROLE_MANAGER")).status())
                    .as("중지하면 자리가 남").isEqualTo(200);
            assertThat(asSuper("POST", "/v1/admin/accounts/" + first + "/resume", null).code()).isEqualTo("AUTH-409-08");
        } finally {
            jdbc.update("update tb_admin_account_limit set max_system = 10, max_admin = 20, max_manager = 30, max_analyst = 10");
        }
    }

    @Test
    @DisplayName("관리자 활동 기록: 성공·거절·로그인 실패가 남고, 최고관리자만 조건으로 찾고 내려받으며, 오래된 기록만 지워진다")
    void adminActivityLog() throws Exception {
        String path = "/v1/admin/activity-logs";
        assertThat(asSuper("POST", "/v1/admin/accounts", Map.of("loginId", "actlog01", "name", "매니저", "role", "ROLE_MANAGER")).status()).isEqualTo(200);
        assertThat(asSuper("POST", "/v1/admin/accounts/actlog01/suspend", null).status()).isEqualTo(200);
        assertThat(asManager("POST", "/v1/admin/accounts/actlog01/resume", null).status()).isEqualTo(403);
        assertThat(post("/v1/login/admin", Map.of("loginId", "nobody99", "password", PASSWORD), Map.of("X-Device-Id", "d")).status()).isEqualTo(400);

        JsonNode logs = waitForLogs(path + "?target=actlog01", 3);
        assertThat(logs.get(0).path("action").asString()).isEqualTo("ADMIN_RESUME");
        assertThat(logs.get(0).path("success").asBoolean()).isFalse();
        assertThat(logs.get(0).path("errorCode").asString()).startsWith("COMMON-403");
        assertThat(logs.get(1).path("action").asString()).isEqualTo("ADMIN_SUSPEND");
        assertThat(logs.get(1).path("changes").get(0).path("after").asString()).isEqualTo("이용 정지");
        assertThat(logs.get(2).path("action").asString()).isEqualTo("ADMIN_CREATE");
        assertThat(waitForLogs(path + "?loginId=nobody99&action=ADMIN_LOGIN", 1).get(0).path("userUuid").isNull()).isTrue();

        signupAndActivate("named_1@example.com", "01011110329", "ci-named-1");
        Long namedId = jdbc.queryForObject("select user_id from tb_user order by user_id desc limit 1", Long.class);
        String namedUuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, namedId);
        String realName = encryption.decrypt(jdbc.queryForObject("select name from tb_user_privacy where user_id = ?", String.class, namedId));
        adminActivityService.record(new com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent(java.time.Instant.now(), "other-admin",
                com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, "MEMBER_VIEW", "회원 상세 조회", namedUuid, null, List.of(), "GET", "/v1/admin/members", 200, null, null));
        String named = "?action=MEMBER_VIEW&name=" + java.net.URLEncoder.encode(realName, StandardCharsets.UTF_8);
        assertThat(waitForLogs(path + named, 1).get(0).path("target").asString()).isEqualTo(namedUuid);
        assertThat(asSuper("GET", path + "?name=nobody", null).body().path("data").path("totalElements").asInt()).isZero();

        assertThat(asManager("GET", path, null).status()).as("매니저는 볼 수 없음").isEqualTo(403);
        assertThat(asAdmin("GET", path, null).status()).as("관리자도 볼 수 없음").isEqualTo(403);
        assertThat(asManager("GET", path + "/export", null).status()).isEqualTo(403);
        HttpRequest export = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path + "/export?target=actlog01"))
                .header("X-Gateway-Secret", GATEWAY_SECRET).header("X-User-Id", "9002").header("X-User-Uuid", "test-admin").header("X-User-Role", "ROLE_SYSTEM").GET().build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> csv = client.send(export, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(csv.statusCode()).isEqualTo(200);
            assertThat(csv.headers().firstValue("Content-Type").orElse("")).startsWith("text/csv");
            assertThat(csv.body().lines()).hasSize(4);
        }

        jdbc.update("insert into tb_admin_activity_log (occurred_at, action, action_name, target, http_method, path, http_status)"
                + " values (date_sub(now(6), interval 366 day), 'OLD', '예전', 'old-log', 'GET', '/old', 200), (date_sub(now(6), interval 364 day), 'OLD', '예전', 'old-log', 'GET', '/old', 200)");
        activityCleaner.deleteExpired();
        assertThat(jdbc.queryForObject("select count(*) from tb_admin_activity_log where target = 'old-log'", Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("다른 서비스가 보낸 관리자 활동은 같은 이벤트가 두 번 와도 한 번만 저장된다")
    void adminActivityFromOtherService() {
        var event = com.nova.anonymousplanet.messaging.event.NovaEvent.of(com.nova.anonymousplanet.messaging.topic.AdminActivityTopic.RECORDED,
                new com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent(java.time.Instant.now(), "other-admin",
                        com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, "CODE_CREATE", "공통 코드 추가", "KAFKA_CODE", null, List.of(),
                        "POST", "/v1/admin/codes", 200, null, "203.0.113.10"));
        org.springframework.kafka.support.KafkaUtils.setConsumerGroupId("nova-auth-service-group");
        try {
            activityConsumer.onRecorded(event);
            activityConsumer.onRecorded(event);
        } finally {
            org.springframework.kafka.support.KafkaUtils.clearConsumerGroupId();
        }
        assertThat(jdbc.queryForObject("select count(*) from tb_admin_activity_log where target = 'KAFKA_CODE'", Integer.class)).isEqualTo(1);
    }

    @Autowired
    com.nova.anonymousplanet.auth.messaging.consumer.AdminActivityConsumer activityConsumer;

    @Autowired
    com.nova.anonymousplanet.auth.service.AdminActivityCleaner activityCleaner;

    /** 기록은 응답을 보낸 뒤에 저장되므로 잠깐 기다린다 */
    private JsonNode waitForLogs(String path, int count) throws Exception {
        JsonNode logs = null;
        for (int i = 0; i < 50; i++) {
            logs = asSuper("GET", path, null).body().path("data").path("content");
            if (logs.size() >= count) {
                break;
            }
            Thread.sleep(100);
        }
        assertThat(logs.size()).isEqualTo(count);
        return logs;
    }

    private Result asManager(String method, String path, Object body) throws Exception {
        return asUser(method, path, body, 9_001L, "test-manager", Map.of("X-User-Role", "ROLE_MANAGER"));
    }

    private Result asAdmin(String method, String path, Object body) throws Exception {
        return asUser(method, path, body, 9_002L, "test-admin", Map.of("X-User-Role", "ROLE_ADMIN"));
    }

    private Result asSuper(String method, String path, Object body) throws Exception {
        return asUser(method, path, body, 9_003L, "test-super", Map.of("X-User-Role", "ROLE_SYSTEM"));
    }

    @Test
    @DisplayName("관리자 권한 변경·삭제: 바뀌면 세션이 끊기고 새 권한으로 로그인되며, 서로를 동시에 내려도 최고관리자 한 명은 남는다")
    void adminRoleChangeAndDelete() throws Exception {
        Map<String, String> pc = Map.of("X-Device-Id", "role-pc");
        String accounts = "/v1/admin/accounts/";
        Result login = newAdminLogin("rolea01", "ROLE_MANAGER", pc);
        assertThat(asAdmin("PUT", accounts + "rolea01/role", Map.of("role", "ROLE_SYSTEM")).status()).as("관리자는 바꿀 수 없음").isEqualTo(403);
        assertThat(asSuper("PUT", accounts + "rolea01/role", Map.of("role", "ROLE_SYSTEM")).status()).isEqualTo(200);
        assertThat(refresh(login.token().path("refreshToken").asString()).status()).as("열려 있던 세션").isEqualTo(401);
        assertThat(roleOf("rolea01")).isEqualTo("ROLE_SYSTEM");
        assertThat(post("/v1/login/admin", Map.of("loginId", "rolea01", "password", PASSWORD), pc).status()).isEqualTo(200);
        newAdminLogin("roleb01", "ROLE_SYSTEM", pc);

        String others = "role_code = 'ROLE_SYSTEM' and status_code = 'NORMAL' and login_id not in ('rolea01', 'roleb01')";
        List<Long> paused = jdbc.queryForList("select user_id from tb_user where " + others, Long.class);
        try {
            paused.forEach(id -> updateAccount("update tb_user set status_code = 'SUSPENDED' where user_id = ?", id));
            Map<String, String> role = Map.of("X-User-Role", "ROLE_SYSTEM");
            List<java.util.concurrent.Callable<Result>> demotions = List.of(
                    () -> asUser("PUT", accounts + "roleb01/role", Map.of("role", "ROLE_MANAGER"), 1L, uuidOf("rolea01"), role),
                    () -> asUser("PUT", accounts + "rolea01/role", Map.of("role", "ROLE_MANAGER"), 2L, uuidOf("roleb01"), role));
            List<Result> results = new java.util.ArrayList<>();
            try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
                for (var done : pool.invokeAll(demotions)) {
                    results.add(done.get());
                }
            }
            assertThat(results).extracting(Result::status).containsExactlyInAnyOrder(200, 409);
            assertThat(results).filteredOn(result -> result.status() == 409).extracting(Result::code).containsExactly("AUTH-409-04");
            assertThat(List.of(roleOf("rolea01"), roleOf("roleb01"))).containsExactlyInAnyOrder("ROLE_SYSTEM", "ROLE_MANAGER");
        } finally {
            paused.forEach(id -> updateAccount("update tb_user set status_code = 'NORMAL' where user_id = ?", id));
        }

        for (String loginId : List.of("rolea01", "roleb01")) {
            assertThat(asSuper("DELETE", accounts + loginId, null).status()).isEqualTo(200);
            assertThat(asSuper("DELETE", accounts + loginId, null).code()).isEqualTo("AUTH-404-01");
        }
        assertThat(post("/v1/login/admin", Map.of("loginId", "rolea01", "password", PASSWORD), pc).status()).as("삭제한 관리자").isEqualTo(410);
        assertThat(asSuper("POST", "/v1/admin/accounts", Map.of("loginId", "rolea01", "name", "새관리자", "role", "ROLE_ADMIN")).code())
                .as("아이디는 다시 쓸 수 없음").isEqualTo("AUTH-409-07");
    }

    /** 관리자를 추가하고 초기 비밀번호를 PASSWORD 로 바꿔 로그인한다 */
    private Result newAdminLogin(String loginId, String role, Map<String, String> device) throws Exception {
        Result created = asSuper("POST", "/v1/admin/accounts", Map.of("loginId", loginId, "name", "관리자", "role", role));
        assertThat(created.status()).isEqualTo(200);
        Result login = post("/v1/login/admin/password", Map.of("loginId", loginId, "currentPassword", created.body().path("data").path("initialPassword").asString(""),
                "newPassword", PASSWORD, "newPasswordConfirm", PASSWORD), device);
        assertThat(login.status()).as("초기 비밀번호 변경: %s", login.code()).isEqualTo(200);
        return login;
    }

    private String roleOf(String loginId) {
        return jdbc.queryForObject("select role_code from tb_user where login_id = ?", String.class, loginId);
    }

    private String uuidOf(String loginId) {
        return jdbc.queryForObject("select user_uuid from tb_user where login_id = ?", String.class, loginId);
    }

    @Test
    @DisplayName("전체 로그아웃하면 모든 기기의 토큰을 다시 쓸 수 없다")
    void logoutAllDevices() throws Exception {
        signupAndActivate("devices@example.com", "01011110006", "ci-devices");
        String phone = login("devices@example.com", "phone").token().path("refreshToken").asString();
        String tablet = login("devices@example.com", "tablet").token().path("refreshToken").asString();
        Map<String, Object> user = jdbc.queryForMap("select user_id, user_uuid from tb_user order by user_id desc limit 1");
        Map<String, String> gatewayHeaders = Map.of(
                "X-User-Id", user.get("user_id").toString(), "X-User-Uuid", user.get("user_uuid").toString(),
                "X-User-Role", "ROLE_USER", "X-User-Status", "NORMAL");

        assertThat(post("/v1/logout/all", Map.of(), gatewayHeaders).status()).isEqualTo(200);

        assertThat(refresh(phone).status()).isEqualTo(401);
        assertThat(refresh(tablet).status()).isEqualTo(401);
    }

    @Autowired
    org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Autowired
    com.nova.anonymousplanet.auth.service.MemberAccountService memberAccountService;

    @Autowired
    org.springframework.context.ApplicationEventPublisher events;

    @Test
    @DisplayName("내부 계정 API: 다른 서비스가 부르면 정지와 로그아웃이 함께 되고 이벤트가 나간다. 게이트웨이를 거친 요청은 403, 탈퇴하지 않은 회원의 삭제는 409")
    void internalAccountApi() throws Exception {
        signupAndActivate("internal@example.com", "01011110997", "ci-internal");
        Long userId = userIdOf("internal@example.com");
        String uuid = uuidOf(userId);
        // 1시간 안에 다시 로그인하면 마지막 로그인이 바뀌지 않아 이벤트도 없다
        updateAccount("update tb_user set last_login_at = ? where user_id = ?", LocalDateTime.now().minusHours(2), userId);
        assertThat(login("internal@example.com", "phone").status()).isEqualTo(200);
        assertThat(redis.hasKey("refresh:" + uuid)).isTrue();

        String suspend = "/" + userId + "/suspend";
        Map<String, Object> reason = Map.of("reason", "욕설 & 비방", "startedAt", "2026-12-28 10:00:00");
        assertThat(internal("nova-gateway-server", "POST", suspend, reason, userId, uuid).status()).isEqualTo(403);
        assertThat(internal(null, "POST", suspend, reason, userId, uuid).status()).isEqualTo(403);
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId)).isEqualTo("NORMAL");
        assertThat(internal("nova-member-service", "POST", suspend, Map.of("reason", "일시 없음"), userId, uuid).status()).isEqualTo(400);

        assertThat(internal("nova-member-service", "POST", suspend, reason, userId, uuid).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId)).isEqualTo("SUSPENDED");
        assertThat(redis.hasKey("refresh:" + uuid)).as("바로 로그아웃된다").isFalse();
        assertThat(internal("nova-member-service", "GET", "/" + userId + "/detail", null, userId, uuid).body().path("suspendedReason").asString())
                .as("서비스끼리는 특수문자를 바꾸지 않는다").isEqualTo("욕설 & 비방");
        assertThat(internal("nova-member-service", "POST", "/" + userId + "/purge", Map.of("withdrawnBefore", "2099-01-01 00:00:00", "releaseIdentity", true), userId, uuid).status()).isEqualTo(409);

        assertThat(internal("nova-member-service", "POST", "/" + userId + "/resume", null, userId, uuid).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId)).isEqualTo("NORMAL");
        assertThat(internal("nova-member-service", "PUT", "/me/address", Map.of("city", "부산", "district", "해운대구"), userId, uuid).status()).isEqualTo(200);
        assertThat(internal("nova-member-service", "GET", "/me", null, userId, uuid).body().path("city").asString()).isEqualTo("부산");

        assertAccountEvents(userId, List.of("nova.account.login.v1", "nova.account.status-change.v1", "nova.account.address-change.v1"));
        assertThat(sent).filteredOn(message -> message.startsWith("nova.account.address")).as("주소 원래 값은 보내지 않는다").noneMatch(message -> message.contains("부산"));
    }

    private void assertAccountEvents(Long userId, List<String> topics) throws InterruptedException {
        for (int i = 0; i < 150 && !topics.stream().allMatch(topic -> sent.stream().anyMatch(message -> isAccountEvent(message, topic, userId))); i++) {
            Thread.sleep(100); // OutboxRelay 가 1초마다 보낸다
        }
        assertThat(topics).allMatch(topic -> sent.stream().anyMatch(message -> isAccountEvent(message, topic, userId)));
    }

    private static boolean isAccountEvent(String message, String topic, Long userId) {
        return message.startsWith(topic) && message.contains("\"userId\":" + userId + ",");
    }

    /** 다른 서비스가 부르는 것처럼 내부 계정 API 를 부른다. 내부 API 는 body 로 감싸지 않는다 */
    private Result internal(String caller, String method, String path, Object body, Long userId, String userUuid) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/internal/v1/accounts" + path))
                .header("Content-Type", "application/json")
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        if (caller != null) {
            request.header("X-Service-Name", caller);
        }
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body().isBlank() ? "{}" : response.body()));
        }
    }

    @Test
    @DisplayName("계정 사본: 정지·해제·로그인·탈퇴를 member 에 알리고, 취소되면 알리지 않는다")
    void accountCopyFollowsAccount() throws Exception {
        signupAndActivate("copy-me@example.com", "01011110993", "ci-copy-me");
        Long meId = userIdOf("copy-me@example.com");

        memberAccountService.suspend(meId, "검사", java.time.LocalDateTime.now(), null);
        memberAccountService.resume(meId);
        updateAccount("update tb_user set last_login_at = ? where user_id = ?", LocalDateTime.now().minusHours(2), meId); // 1시간 안의 로그인은 알리지 않는다
        assertThat(login("copy-me@example.com", "phone").status()).isEqualTo(200);
        assertAccountEvents(meId, List.of(AccountTopic.STATUS_CHANGED.getTopic(), AccountTopic.LOGGED_IN.getTopic()));

        // 저장이 취소되면 알림도 남지 않는다. 트랜잭션 밖에서는 올릴 수 없다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            events.publishEvent(new com.nova.anonymousplanet.auth.service.AccountEvent.StatusChanged(meId, com.nova.anonymousplanet.core.constant.UserStatusCode.SUSPENDED, null));
            tx.setRollbackOnly();
        });
        assertThatThrownBy(() -> events.publishEvent(new com.nova.anonymousplanet.auth.service.AccountEvent.LoggedIn(meId, null)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("샘플 계정: 한 번만 만들고, 상태를 나눠 둔다")
    void sampleAccounts() {
        var creator = beanFactory.createBean(com.nova.anonymousplanet.auth.signup.sample.SampleAccountCreator.class);
        String count = "SELECT COUNT(*) FROM tb_user";
        long users = jdbc.queryForObject(count, Long.class);

        // 다른 테스트에 섞이지 않게 확인한 뒤 되돌린다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            creator.create(PASSWORD);
            userRepository.flush();
            creator.create(PASSWORD); // 이미 있으므로 다시 만들지 않는다
            assertThat(jdbc.queryForObject(count, Long.class)).isEqualTo(users + 64);
            for (var expected : Map.of("PENDING", 7, "SUSPENDED", 3, "WITHDRAWN", 2).entrySet()) {
                assertThat(jdbc.queryForObject(count + " where status_code = ? and email_hash in (" + sampleEmailHashes() + ")", Integer.class, expected.getKey()))
                        .as(expected.getKey()).isEqualTo(expected.getValue());
            }
        });
        assertThat(jdbc.queryForObject(count, Long.class)).isEqualTo(users);
    }

    private String sampleEmailHashes() {
        return java.util.stream.IntStream.rangeClosed(1, 60)
                .mapToObj(i -> "'" + encryptionProvider.hashForSearch("member%02d@example.com".formatted(i)) + "'")
                .collect(java.util.stream.Collectors.joining(","));
    }
}
