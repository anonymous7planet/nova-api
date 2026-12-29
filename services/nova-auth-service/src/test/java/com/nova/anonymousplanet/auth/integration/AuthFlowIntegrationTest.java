package com.nova.anonymousplanet.auth.integration;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.signup.configuration.MemberSignupProperties;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.image.TestImages;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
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
import static org.mockito.Mockito.doAnswer;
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

    @LocalServerPort
    int port;

    @Autowired
    com.nova.anonymousplanet.auth.member.service.ServiceModeService serviceModeService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    UserRepository userRepository;

    @Autowired
    UserProfileRepository userProfileRepository;

    @MockitoBean
    OutboxMessageSender outboxMessageSender;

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
    @DisplayName("Flyway V3: 프로필에 맞선 항목 칸이 생기고, 관심사 테이블이 생긴다")
    void matchProfileColumns() {
        List<String> columns = jdbc.queryForList(
                "select column_name from information_schema.columns where table_schema = database() and table_name = 'tb_user_profile'"
                        + " and column_name in ('nickname', 'body_type', 'income_range', 'marital_status', 'has_children', 'marriage_plan', 'sibling_order')",
                String.class);
        assertThat(columns).hasSize(7);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.tables where table_schema = database() and table_name = 'tb_user_hobby'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("가입하면 맞선 항목·자기소개·관심사(중복 제거)를 저장하고, 응답 토큰으로 바로 이어서 쓸 수 있다")
    void signupStoresMatchItemsAndReturnsToken() throws Exception {
        Result result = signup("match@example.com", "01011110031", "ci-match");
        assertThat(result.status()).as("가입 응답: %s", result.body()).isEqualTo(200);
        assertThat(result.body().path("data").path("email").asString()).isEqualTo("match@example.com");

        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        Map<String, Object> profile = jdbc.queryForMap("select * from tb_user_profile where user_id = ?", userId);
        assertThat(profile).containsEntry("body_type", "MUSCULAR").containsEntry("income_range", "FROM_70M_TO_100M")
                .containsEntry("marital_status", "SINGLE").containsEntry("has_children", "N")
                .containsEntry("marriage_plan", "WITHIN_2Y").containsEntry("sibling_order", "THIRD_OR_LATER");
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId)).isEqualTo("NORMAL");
        assertThat(jdbc.queryForList("select hobby_code from tb_user_hobby where user_id = ? order by id", String.class, userId))
                .containsExactly("TRAVEL", "MOVIE");
        assertThat(jdbc.queryForList("select title from tb_user_introduction where user_id = ? order by id", String.class, userId))
                .containsExactly("주말", "음식");

        Result refreshed = refresh(result.token().path("refreshToken").asString());
        assertThat(refreshed.status()).as("가입 응답의 토큰은 로그인 토큰과 같다").isEqualTo(200);
    }

    /** 프로필 사진 교체 요청 (multipart). 게이트웨이가 넣어 주는 로그인 회원 헤더를 직접 넣는다 */
    private HttpResponse<String> putImages(Long userId, String userUuid, int count, Integer idPhotoOrder) throws Exception {
        String boundary = "nova-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (int i = 0; i < count; i++) {
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"files\"; filename=\"p" + i
                    + ".png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            body.writeBytes(TestImages.png(2000, 1000));
            body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        if (idPhotoOrder != null) {
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"idPhotoOrder\"\r\n\r\n" + idPhotoOrder + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/members/me/profile-images"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private HttpResponse<byte[]> getImage(String url, Long userId) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + url.substring("/api/auth".length())))
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .GET()
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        }
    }

    @Test
    @DisplayName("프로필 사진 3장을 올리면 줄여서 저장하고 보기 주소로 받을 수 있으며, 다시 올리면 예전 사진은 사라진다")
    void profileImages() throws Exception {
        signupAndActivate("photo@example.com", "01011110041", "ci-photo");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);

        HttpResponse<String> first = putImages(userId, uuid, 3, null);
        assertThat(first.statusCode()).as("사진 올리기 응답: %s", first.body()).isEqualTo(200);
        JsonNode images = JSON.readTree(first.body()).path("data");
        assertThat(images.size()).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from tb_profile_image where user_id = ?", Integer.class, userId)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select isMain from tb_profile_image where user_id = ? and sortOrder = 1", String.class, userId)).isEqualTo("Y");

        String oldUrl = images.get(0).path("url").asString();
        HttpResponse<byte[]> image = getImage(oldUrl, userId);
        assertThat(image.statusCode()).isEqualTo(200);
        assertThat(image.headers().firstValue("Content-Type")).hasValue("image/jpeg");
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(image.body()));
        assertThat(decoded.getWidth()).as("긴 변 1280px로 줄인다").isEqualTo(1280);
        assertThat(decoded.getHeight()).isEqualTo(640);

        String oldKey = jdbc.queryForObject("select imageUrl from tb_profile_image where user_id = ? and sortOrder = 1", String.class, userId);
        assertThat(IMAGE_DIR.resolve(oldKey)).exists();

        HttpResponse<String> second = putImages(userId, uuid, 4, 2);
        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from tb_profile_image where user_id = ?", Integer.class, userId)).isEqualTo(4);
        assertThat(getImage(oldUrl, userId).statusCode()).as("교체된 사진은 볼 수 없다").isEqualTo(404);
        assertThat(IMAGE_DIR.resolve(oldKey)).as("트랜잭션이 끝나면 예전 파일을 지운다").doesNotExist();

        jdbc.update("update tb_user_profile set dating_enabled_yn = 'Y' where user_id = ?", userId); // 소개팅/맞선을 켠 회원은 3장부터
        HttpResponse<String> tooFew = putImages(userId, uuid, 2, 1);
        assertThat(tooFew.statusCode()).isEqualTo(400);
        assertThat(tooFew.body()).contains("AUTH-400-08");
        assertThat(putImages(userId, uuid, 4, null).body()).as("소개팅/맞선은 증명사진이 필수").contains("AUTH-400-28");

        // 이미 올린 사진으로 증명사진 바꾸기: 동시에 서로 다른 사진을 골라도 한 장만 남는다
        String idPhotos = "select count(*) from tb_profile_image where id_photo_yn = 'Y' and user_id = ?";
        assertThat(jdbc.queryForObject("select sortOrder from tb_profile_image where id_photo_yn = 'Y' and user_id = ?", Integer.class, userId)).isEqualTo(2);
        List<Long> imageIds = jdbc.queryForList("select id from tb_profile_image where user_id = ? order by sortOrder", Long.class, userId);
        String api = "/v1/members/me/profile-images/";
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        assertThat(together(List.of(
                () -> asUser("PUT", api + imageIds.get(0) + "/id-photo", null, userId, uuid, asMember),
                () -> asUser("PUT", api + imageIds.get(2) + "/id-photo", null, userId, uuid, asMember),
                () -> asUser("PUT", api + imageIds.get(3) + "/id-photo", null, userId, uuid, asMember)))).containsOnly(200);
        assertThat(jdbc.queryForObject(idPhotos, Integer.class, userId)).isEqualTo(1);
        assertThat(asUser("PUT", api + "0/id-photo", null, userId, uuid, asMember).code()).isEqualTo("AUTH-404-02");
        assertThat(jdbc.queryForObject(idPhotos, Integer.class, userId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from tb_profile_image where user_id = ?", Integer.class, userId)).isEqualTo(4);
    }

    @Test
    @DisplayName("같은 닉네임으로는 가입할 수 없다 (409)")
    void rejectsDuplicateNickname() throws Exception {
        Map<String, Object> first = signupBody("nick1@example.com", "01011110032", "ci-nick-1");
        first.put("nickname", "같은닉네임");
        assertThat(signup(first).status()).isEqualTo(200);

        Map<String, Object> second = signupBody("nick2@example.com", "01011110033", "ci-nick-2");
        second.put("nickname", "같은닉네임");
        Result duplicate = signup(second);
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.code()).isEqualTo("AUTH-409-03");
    }

    @Test
    @DisplayName("Flyway: JPA 로 만든 기존 DB 는 baseline-on-migrate 면 V1 을 건너뛰고 데이터를 지킨다")
    void flywayKeepsExistingDatabase() {
        // 로컬 DB 와 같은 상황: Flyway 기록 없이 테이블과 데이터만 있다 (다른 테스트와 섞이지 않게 DB 를 따로 쓴다)
        DriverManagerDataSource existing = new DriverManagerDataSource(
                MYSQL.getJdbcUrl().replace("/" + MYSQL.getDatabaseName(), "/existing_db") + "?createDatabaseIfNotExist=true",
                "root", MYSQL.getPassword());
        JdbcTemplate existingJdbc = new JdbcTemplate(existing);
        existingJdbc.execute("create table tb_user like " + MYSQL.getDatabaseName() + ".tb_user");
        existingJdbc.execute("create table tb_user_privacy like " + MYSQL.getDatabaseName() + ".tb_user_privacy"); // V2 가 고치는 테이블
        existingJdbc.execute("alter table tb_user_privacy drop index idx_user_privacy_city_hash, drop column city_hash"); // V29 가 추가하는 칸
        existingJdbc.execute("create table tb_user_profile like " + MYSQL.getDatabaseName() + ".tb_user_profile"); // V3 가 고치는 테이블
        existingJdbc.execute("create table tb_profile_image like " + MYSQL.getDatabaseName() + ".tb_profile_image"); // V41 이 고치는 테이블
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
                + " drop column suspended_reason, drop column suspended_at, drop column suspended_until, drop column purged_at, drop column birth_date, drop column gender, drop index idx_user_created_at, drop index idx_user_report_count"); // V6·V7·V8·V17·V27·V29 가 추가하는 칸, V13 이 추가하는 인덱스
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
        Flyway.configure().dataSource(existing).load().migrate();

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
    }

    private static final String ACCOUNT_COPY = "user_id, user_uuid, account_status_code, last_login_at, joined_at, withdrawn_at, report_count, city, city_hash, district";

    /** 계정 표의 원본. 프로필이 있는 회원만 */
    private List<Map<String, Object>> accounts() {
        return jdbc.queryForList("select u.user_id, u.user_uuid, u.status_code as account_status_code, u.last_login_at, u.created_at as joined_at, u.withdrawn_at, u.report_count,"
                + " v.city, v.city_hash, v.district from tb_user_profile p join tb_user u on u.user_id = p.user_id left join tb_user_privacy v on v.user_id = p.user_id order by u.user_id");
    }

    /** 모든 테스트가 끝날 때마다, 프로필의 계정 사본이 원본과 같은지 본다. 사본을 맞추지 않고 계정을 바꾸는 코드가 생기면 실패한다 */
    @AfterEach
    void accountCopiesAreSame() {
        assertThat(jdbc.queryForList("select " + ACCOUNT_COPY + " from tb_user_profile order by user_id")).as("프로필의 계정 사본").isEqualTo(accounts());
    }

    /** 계정 표를 SQL 로 직접 바꾼다. 서비스를 거치지 않으므로 프로필의 사본도 여기서 맞춘다 */
    private void updateAccount(String sql, Object... args) {
        accountCopiesAreSame(); // 앞에서 이미 달라진 것을 덮어 가리지 않게 한다
        jdbc.update(sql, args);
        accounts().forEach(a -> jdbc.update("update tb_user_profile set account_status_code = ?, last_login_at = ?, joined_at = ?, withdrawn_at = ?, report_count = ?,"
                        + " city = ?, city_hash = ?, district = ? where user_id = ?", a.get("account_status_code"), a.get("last_login_at"), a.get("joined_at"), a.get("withdrawn_at"),
                a.get("report_count"), a.get("city"), a.get("city_hash"), a.get("district"), a.get("user_id")));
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

    /** 계정을 만들고 이어서 프로필까지 저장한다. 둘 다 되면 가입 응답(토큰)을, 실패하면 실패한 쪽의 응답을 돌려준다 */
    private Result signup(Map<String, Object> body) throws Exception {
        Result account = post("/v1/signup", body, Map.of("X-Device-Id", "signup-device"));
        if (account.status() != 200) {
            return account;
        }
        Result profile = createProfile(body);
        if (profile.status() == 200) { // 가입할 때 받지 않는 나머지 항목을 채운다
            Long userId = userIdOf(body.get("email").toString());
            profile = asUser("PUT", "/v1/members/me/profile", body, userId, uuidOf(userId), Map.of("X-User-Role", "ROLE_USER"));
        }
        return profile.status() == 200 ? account : profile;
    }

    private Result createProfile(Map<String, Object> body) throws Exception {
        return createProfile(body, TestImages.png(40, 20));
    }

    /** 가입 2단계 (multipart). 받지 않는 항목도 함께 보내 무시되는지 본다. 동시에 가입하는 테스트가 있어 회원 번호는 이메일로 찾는다 */
    private Result createProfile(Map<String, Object> body, byte[] photo) throws Exception {
        Long userId = userIdOf(body.get("email").toString());
        String boundary = "nova-" + UUID.randomUUID();
        ByteArrayOutputStream parts = new ByteArrayOutputStream();
        for (Map.Entry<String, Object> item : body.entrySet()) {
            if (item.getKey().equals("introductions")) {
                continue; // 묶음 값이라 multipart 로 보낼 수 없다
            }
            for (Object value : item.getValue() instanceof List<?> list ? list : List.of(item.getValue())) {
                parts.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + item.getKey() + "\"\r\nContent-Type: text/plain; charset=UTF-8\r\n\r\n"
                        + value + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
        }
        parts.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"p.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        parts.writeBytes(photo);
        parts.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/members/me/profile"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", uuidOf(userId))
                .header("X-User-Role", "ROLE_USER")
                .POST(HttpRequest.BodyPublishers.ofByteArray(parts.toByteArray()))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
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

        Map<String, Object> profile = jdbc.queryForMap("select * from tb_user_profile order by user_id desc limit 1");
        assertThat(profile).containsEntry("gender", "M").containsEntry("mbti", "ISTJ").containsEntry("bloodType", "A+")
                .containsEntry("educationLevel", "UNIVERSITY").containsEntry("jobCategory", "OFFICE").containsEntry("religion", "NONE");
        assertThat(jdbc.queryForMap("select * from tb_user order by user_id desc limit 1").values())
                .as("프론트가 loginProvider로 무엇을 보내도(DANBY) 이메일 가입은 LOCAL").contains("LOCAL", "NORMAL").doesNotContain("DANBY");
    }

    @Test
    @DisplayName("이용 서비스: 나이에 맞게 정해지고, 고를 수 있는 나이만 바꾸며, 생일이 지나면 옮겨진다. 가장 긴 코드(MATCH_PENDING)도 저장된다")
    void storesServiceModeInProfile() throws Exception {
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        Map<String, Object> body = signupBody("mode@example.com", "01011110011", "ci-mode");
        body.put("birthDate", today.minusYears(20).toString());
        assertThat(signup(body).status()).isEqualTo(200);
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        assertThat(serviceMode(userId)).isEqualTo("DATE");

        UserProfileEntity profile = userProfileRepository.findById(userId).orElseThrow();
        profile.applyForMatchMode();
        userProfileRepository.save(profile);
        assertThat(serviceMode(userId)).isEqualTo("MATCH_PENDING");

        String uuid = uuidOf(userId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String api = "/v1/members/me/service-mode";
        assertThat(asUser("PUT", api, Map.of("serviceMode", "MATCH"), userId, uuid, asMember).status()).isEqualTo(400);
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", today.minusYears(24), userId);
        assertThat(asUser("PUT", api, Map.of("serviceMode", "MATCH"), userId, uuid, asMember).body().path("data").path("selectable").size()).isEqualTo(2);
        assertThat(serviceMode(userId)).isEqualTo("MATCH");
        assertThat(asUser("PUT", api, Map.of("serviceMode", "DATE"), userId, uuid, asMember).status()).isEqualTo(200);

        serviceModeService.moveByAge();
        assertThat(serviceMode(userId)).as("24~30세는 고른 대로").isEqualTo("DATE");
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", today.minusYears(31), userId);
        serviceModeService.moveByAge();
        assertThat(serviceMode(userId)).as("31세가 되면 맞선").isEqualTo("MATCH");
        assertThat(asUser("GET", api, null, userId, uuid, asMember).body().path("data").path("selectable").size()).isEqualTo(1);
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", today.minusYears(23), userId);
        serviceModeService.moveByAge();
        assertThat(serviceMode(userId)).as("나이 설정이 바뀐 경우").isEqualTo("DATE");
    }

    private String serviceMode(Long userId) {
        return jdbc.queryForObject("select service_mode_code from tb_user_profile where user_id = ?", String.class, userId);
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
        doAnswer(invocation -> {
            OutboxMessage message = invocation.getArgument(0);
            if (!message.payload().contains("event@example.com")) {
                return null; // 다른 테스트의 가입 이벤트
            }
            if (failures.getAndIncrement() == 0) {
                storedPayloads.add(jdbc.queryForObject("select payload from tb_outbox_event where id = ?", String.class, message.id()));
                throw new IllegalStateException("Kafka 꺼짐");
            }
            // 보내는 순간 다른 DB 연결에서도 회원이 보여야 저장이 확정된 것이다
            String uuid = JSON.readTree(message.payload()).path("payload").path("userUuid").asString();
            assertThat(message.topic()).isEqualTo("nova.user.registration.v1");
            savedUsers.add(jdbc.queryForObject("select count(*) from tb_user where user_uuid = ?", Integer.class, uuid));
            return null;
        }).when(outboxMessageSender).send(any());

        assertThat(signup("event@example.com", "01011110007", "ci-event").status()).isEqualTo(200);

        assertThat(savedUsers.poll(15, TimeUnit.SECONDS)).isEqualTo(1);
        assertThat(failures).hasValue(2);
        assertThat(storedPayloads).hasSize(1).noneMatch(payload -> payload.contains("event@example.com"));

        assertThat(signup("event@example.com", "01011110008", "ci-event-2").status()).isEqualTo(409);
        assertThat(savedUsers.poll(2, TimeUnit.SECONDS)).isNull();
    }

    @Test
    @DisplayName("가입하고 프로필을 저장하지 않으면 회원 기능은 403(AUTH-403-11)이고, 다시 로그인해 이어서 저장할 수 있다. 두 번은 409")
    void profileIsSavedAfterSignup() throws Exception {
        Map<String, Object> body = signupBody("later@example.com", "01011110995", "ci-later");
        Result account = post("/v1/signup", body, Map.of("X-Device-Id", "d"));
        assertThat(account.status()).as("가입 응답: %s", account.body()).isEqualTo(200);
        assertThat(account.body().path("data").path("gender").asString()).isEqualTo("M");
        Long userId = userIdOf("later@example.com");
        String uuid = uuidOf(userId);
        Map<String, String> member = Map.of("X-User-Role", "ROLE_USER");
        assertThat(jdbc.queryForObject("select concat(date(birth_date), ' ', gender) from tb_user where user_id = ?", String.class, userId)).isEqualTo("1990-01-01 M");

        assertThat(login("later@example.com", "phone").status()).as("중간에 나가도 로그인된다").isEqualTo(200);
        for (String path : List.of("/v1/members/me", "/v1/recommendations", "/v1/friends", "/v1/chat-rooms", "/v1/members/me/modes")) {
            assertThat(asUser("GET", path, null, userId, uuid, member).code()).as(path).isEqualTo("AUTH-403-11");
        }
        assertThat(asUser("GET", "/v1/notifications", null, userId, uuid, member).status()).as("프로필이 필요 없는 기능").isEqualTo(200);

        Map<String, Object> tooLong = new HashMap<>(body);
        tooLong.put("nickname", "가".repeat(11));
        assertThat(createProfile(tooLong).status()).isEqualTo(400);
        assertThat(createProfile(body, "사진 아님".getBytes(StandardCharsets.UTF_8)).code()).isEqualTo("AUTH-400-09");
        assertThat(count("select count(*) from tb_user_profile where user_id = ?", userId)).as("사진이 잘못되면 프로필도 저장하지 않는다").isZero();
        assertThat(count("select count(*) from tb_user_hobby where user_id = ?", userId)).isZero();
        body.putAll(Map.of("birthDate", "1970-01-01", "gender", "F")); // 가입할 때 정한 값은 바꿀 수 없다
        Result profile = createProfile(body);
        assertThat(profile.status()).as("프로필 응답: %s", profile.body()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select concat(date(birthDate), ' ', gender) from tb_user_profile where user_id = ?", String.class, userId)).isEqualTo("1990-01-01 M");
        JsonNode mine = asUser("GET", "/v1/members/me", null, userId, uuid, member).body().path("data");
        assertThat(mine.path("nickname").asString()).isEqualTo(body.get("nickname"));
        assertThat(mine.path("hobbies").size()).isEqualTo(2);
        for (String item : List.of("height", "mbti", "bloodType", "jobCategory", "isSmoker")) { // 보내도 받지 않는다
            assertThat(mine.path(item).asString("")).as(item).isEmpty();
        }
        assertThat(jdbc.queryForObject("select concat(friend_enabled_yn, dating_enabled_yn) from tb_user_profile where user_id = ?", String.class, userId)).isEqualTo("YN");
        JsonNode photos = asUser("GET", "/v1/members/me/profile-images", null, userId, uuid, member).body().path("data");
        assertThat(photos.size()).isEqualTo(1);
        assertThat(getImage(photos.path(0).path("url").asString(), userId).statusCode()).as("사진 파일도 저장된다").isEqualTo(200);
        assertThat(createProfile(body).code()).isEqualTo("AUTH-409-26");
    }

    @Test
    @DisplayName("프로필 만들기를 동시에 여러 번 보내도 하나만 저장되고 나머지는 409(AUTH-409-26)")
    void createsProfileOnce() throws Exception {
        Map<String, Object> body = signupBody("twice@example.com", "01011110996", "ci-twice");
        assertThat(post("/v1/signup", body, Map.of("X-Device-Id", "d")).status()).isEqualTo(200);

        List<Result> results = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            for (var future : pool.invokeAll(java.util.Collections.nCopies(4, (java.util.concurrent.Callable<Result>) () -> createProfile(body)))) {
                results.add(future.get());
            }
        }

        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() != 200).extracting(Result::code).containsOnly("AUTH-409-26");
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
    @DisplayName("프로필을 수정하면 DB에 저장되고 내 정보 보기에 나온다 (생년월일은 그대로, 사는 곳은 암호화)")
    void updateProfile() throws Exception {
        signupAndActivate("edit@example.com", "01011110053", "ci-edit");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
        Map<String, Object> body = signupBody("ignored@example.com", "01000000000", "ignored");
        body.putAll(Map.of("nickname", "수정닉" + NICKNAME_SEQ.incrementAndGet(), "city", "부산", "district", "해운대구",
                "jobDetail", "디자이너", "hobbies", List.of("WINE"), "birthDate", "2001-02-03",
                "introductions", List.of(Map.of("title", "새 제목", "content", "새 내용"))));

        Result updated = asUser("PUT", "/v1/members/me/profile", body, userId, uuid, Map.of());

        assertThat(updated.status()).as("수정 응답: %s", updated.body()).isEqualTo(200);
        JsonNode data = updated.body().path("data");
        assertThat(data.path("jobDetail").asString()).isEqualTo("디자이너");
        assertThat(data.path("birthDate").asString()).as("생년월일은 바뀌지 않는다").isEqualTo("1990-01-01");
        assertThat(data.path("account").path("city").asString()).isEqualTo("부산");
        assertThat(data.path("account").path("email").asString()).isEqualTo("edit@example.com");
        assertThat(jdbc.queryForList("select hobby_code from tb_user_hobby where user_id = ?", String.class, userId)).containsExactly("WINE");
        assertThat(jdbc.queryForList("select title from tb_user_introduction where user_id = ?", String.class, userId)).containsExactly("새 제목");
        assertThat(jdbc.queryForObject("select city from tb_user_privacy where user_id = ?", String.class, userId)).as("암호화 저장").isNotEqualTo("부산");

        Result mine = asUser("GET", "/v1/members/me", null, userId, uuid, Map.of());
        assertThat(mine.body().path("data").path("nickname").asString()).isEqualTo(body.get("nickname"));
    }

    @Test
    @DisplayName("묶음별 저장: 보낸 묶음만 바뀌고, 필수 항목을 비우면 아무것도 바뀌지 않으며, 다른 묶음을 동시에 저장해도 모두 남는다")
    void patchProfileAndPreference() throws Exception {
        Long userId = signupForMatch("patch-me", "01011110990", "F");
        String uuid = uuidOf(userId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String api = "/v1/members/me/profile";
        JsonNode before = asUser("GET", "/v1/members/me", null, userId, uuid, asMember).body().path("data");

        Result job = asUser("PATCH", api, Map.of("job", Map.of("jobCategory", before.path("jobCategory").asString(), "jobDetail", "디자이너",
                "incomeRange", before.path("incomeRange").asString())), userId, uuid, asMember);
        assertThat(job.status()).as("수정 응답: %s", job.body()).isEqualTo(200);
        assertThat(job.body().path("data").path("jobDetail").asString()).isEqualTo("디자이너");
        assertThat(job.body().path("data").path("nickname")).isEqualTo(before.path("nickname"));
        assertThat(job.body().path("data").path("hobbies")).isEqualTo(before.path("hobbies"));
        assertThat(asUser("PATCH", api, Map.of(), userId, uuid, asMember).status()).as("묶음 없음").isEqualTo(400);

        // 맞선을 켠 회원: 관심사를 비우면 함께 보낸 학력도 바뀌지 않는다
        Result cleared = asUser("PATCH", api, Map.of("hobby", Map.of("hobbies", List.of()),
                "education", Map.of("educationLevel", before.path("educationLevel").asString(), "university", "바뀌면안됨")), userId, uuid, asMember);
        assertThat(cleared.code()).isEqualTo("AUTH-400-27");
        JsonNode after = asUser("GET", "/v1/members/me", null, userId, uuid, asMember).body().path("data");
        assertThat(after.path("hobbies")).isEqualTo(before.path("hobbies"));
        assertThat(after.path("university")).isEqualTo(before.path("university"));

        // 친구찾기만 쓰면 비울 수 있다
        assertThat(asUser("PUT", "/v1/members/me/modes/DATING", Map.of("enabled", false), userId, uuid, asMember).status()).isEqualTo(200);
        Result empty = asUser("PATCH", api, Map.of("hobby", Map.of("hobbies", List.of()), "introduction", Map.of()), userId, uuid, asMember);
        assertThat(empty.status()).as("비우기 응답: %s", empty.body()).isEqualTo(200);
        assertThat(count("select count(*) from tb_user_hobby where user_id = ?", userId)).isZero();
        assertThat(count("select count(*) from tb_user_introduction where user_id = ?", userId)).isZero();

        // 이상형: 처음 저장하는 회원이 서로 다른 묶음을 동시에 보낸다
        jdbc.update("delete from tb_user_ideal where user_id = ?", userId);
        String ideal = "/v1/members/me/preference";
        assertThat(together(List.of(
                () -> asUser("PATCH", ideal, Map.of("basic", Map.of("minAge", 30, "cities", List.of("제주"))), userId, uuid, asMember),
                () -> asUser("PATCH", ideal, Map.of("lifestyle", Map.of("smoker", "N")), userId, uuid, asMember)))).containsExactly(200, 200);
        JsonNode saved = asUser("GET", ideal, null, userId, uuid, asMember).body().path("data");
        assertThat(saved.path("minAge").asInt()).isEqualTo(30);
        assertThat(saved.path("cities").toString()).contains("제주");
        assertThat(saved.path("smoker").asString()).isEqualTo("N");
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
        Map<String, String> admin = Map.of("X-User-Role", "ROLE_ADMIN");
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

            updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_id = (select user_id from tb_user_profile order by user_id desc limit 1)");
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

            updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_id = (select user_id from tb_user_profile order by user_id desc limit 1)");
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
        updateAccount("update tb_user set role_code = 'ROLE_MANAGER' where user_id = (select user_id from tb_user_profile order by user_id desc limit 1)");
        assertThat(post("/v1/password/reset/code", Map.of("email", "manager@example.com"), Map.of()).status()).isEqualTo(200);

        verify(emailEventProducer, never()).send(any(), any(), any());
        updateAccount("update tb_user set role_code = 'ROLE_USER' where role_code = 'ROLE_MANAGER' and user_id in (select user_id from tb_user_profile)"); // 관리자는 프로필이 없다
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
        assertThat(jdbc.queryForObject("select count(*) from tb_user_profile where user_id = ?", Integer.class, userId)).isEqualTo(1);
        assertThat(refresh(tabletRefresh).status()).as("모든 기기 로그아웃").isEqualTo(401);

        Result relogin = login("bye@example.com", "phone");
        assertThat(relogin.status()).isEqualTo(410);
        assertThat(relogin.code()).isEqualTo("AUTH-410-01");
        assertThat(post("/v1/login", Map.of("email", "bye@example.com", "password", "Wrong1234!@"), Map.of("X-Device-Id", "phone")).code())
                .as("비밀번호가 틀리면 탈퇴 여부를 알려 주지 않는다").isEqualTo("AUTH-400-03");

        Result rejoin = signup("bye@example.com", "01011110055", "ci-bye");
        assertThat(rejoin.status()).isEqualTo(403);
        assertThat(rejoin.code()).isEqualTo("AUTH-403-01");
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
        assertThat(jdbc.queryForObject("select count(*) from tb_user where user_id <> ? and status_code = 'NORMAL' and user_id > ?",
                Integer.class, oldId, oldId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select email_hash from tb_user where user_id = ?", String.class, oldId)).isEqualTo("released:" + oldUuid);
        assertThat(jdbc.queryForObject("select ci_hash from tb_user where user_id = ?", String.class, oldId)).isNull();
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
    @DisplayName("관리자 회원 관리: 조건·연락처로 찾고, 정지하면 바로 로그아웃·로그인 차단, 해제하면 다시 로그인된다")
    void adminMembers() throws Exception {
        signupAndActivate("target_1@example.com", "01011110091", "ci-target-1");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
        jdbc.update("update tb_user_profile set nickname = '찾는_회원', dating_enabled_yn = 'Y' where user_id = ?", userId);
        String refreshToken = login("target_1@example.com", "phone").token().path("refreshToken").asString();

        String keyword = java.net.URLEncoder.encode("는_회", java.nio.charset.StandardCharsets.UTF_8); // _ 는 아무 글자가 아니라 글자 그대로
        String today = java.time.LocalDate.now().toString();
        assertThat(memberUuids("?nickname=" + keyword + "&status=NORMAL&gender=M&serviceMode=MATCH")).containsExactly(uuid);
        assertThat(memberUuids("?nickname=" + keyword + "&status=SUSPENDED")).isEmpty();
        assertThat(memberUuids("?nickname=" + keyword + "&joinedTo=2000-01-01")).isEmpty();
        assertThat(memberUuids("?nickname=" + keyword + "&joinedFrom=2000-01-01&joinedTo=" + today)).containsExactly(uuid);
        assertThat(memberUuids("?nickname=" + java.net.URLEncoder.encode("는%원", java.nio.charset.StandardCharsets.UTF_8))).as("% 도 글자 그대로").isEmpty();
        assertThat(memberUuids("?size=1")).as("최근 가입 순").containsExactly(uuid);

        for (String contact : List.of("target_1@example.com", "010-1111-0091")) {
            Result found = asManager("POST", "/v1/admin/members/search", Map.of("contact", contact));
            assertThat(found.body().path("data").size()).as(contact).isEqualTo(1);
            assertThat(found.body().path("data").get(0).path("userUuid").asString()).isEqualTo(uuid);
        }

        String path = "/v1/admin/members/" + uuid;
        assertThat(asManager("POST", path + "/suspend", Map.of("reason", "욕설 신고")).status()).as("매니저는 정지 불가").isEqualTo(403);
        assertThat(asAdmin("POST", path + "/suspend", Map.of("reason", "욕설 신고")).status()).isEqualTo(200);
        assertThat(refresh(refreshToken).status()).as("열려 있던 세션").isEqualTo(401);
        assertThat(login("target_1@example.com", "phone").code()).isEqualTo("AUTH-403-04");

        Result detail = asManager("GET", path, null);
        assertThat(detail.status()).as("상세 응답: %s", detail.body()).isEqualTo(200);
        JsonNode data = detail.body().path("data");
        assertThat(data.path("summary").path("name").asString()).isEqualTo("홍*동");
        assertThat(data.path("summary").path("status").asString()).isEqualTo("SUSPENDED");
        assertThat(data.path("suspendedReason").asString()).isEqualTo("욕설 신고");
        assertThat(data.path("info").path("account").path("email").asString()).isEqualTo("ta****@example.com");
        assertThat(data.path("info").path("hobbies").size()).isEqualTo(2);

        assertThat(asAdmin("POST", path + "/resume", null).status()).isEqualTo(200);
        assertThat(login("target_1@example.com", "phone").status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select suspended_reason from tb_user where user_id = ?", String.class, userId)).isNull();
    }

    @Test
    @DisplayName("회원 목록 조건: 나이·사는 곳·신고·마지막 로그인으로 찾고, 여러 개면 모두 맞는 회원만, 정한 순서로 나온다")
    void memberSearch() throws Exception {
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        String[] keys = {"search-a", "search-b", "search-c"};
        java.time.LocalDate[] births = {today.minusYears(24), today.minusYears(31).plusDays(1), today.minusYears(31)}; // 만 24세, 30세, 31세
        String[] cities = {"부산", "제주", "제주"};
        int[] reports = {0, 2, 5};
        String[] logins = {"2026-11-30T23:59:59", "2026-12-01T00:00:00", null};
        List<String> uuids = new java.util.ArrayList<>();
        for (int i = 0; i < keys.length; i++) {
            Long id = signupForMatch(keys[i], "0101111094" + i, "F");
            uuids.add(uuidOf(id));
            assertThat(jdbc.queryForObject("select city_hash from tb_user_privacy where user_id = ?", String.class, id)).as("가입할 때 저장").isNotBlank();
            jdbc.update("update tb_user_profile set nickname = ?, birthDate = ? where user_id = ?", "조건검색" + i, births[i], id);
            updateAccount("update tb_user_privacy set city = ?, city_hash = null where user_id = ?", encryptionProvider.encrypt(cities[i]), id);
            updateAccount("update tb_user set report_count = ?, last_login_at = ? where user_id = ?", reports[i],
                    logins[i] == null ? null : java.time.LocalDateTime.parse(logins[i]), id);
        }
        cityHashInitializer.fill(); // 해시가 없던 기존 회원과 같은 상황
        String a = uuids.get(0), b = uuids.get(1), c = uuids.get(2);
        String all = "?nickname=" + java.net.URLEncoder.encode("조건검색", StandardCharsets.UTF_8);
        String jeju = "&city=" + java.net.URLEncoder.encode("제주", StandardCharsets.UTF_8);

        assertThat(memberUuids(all)).as("조건이 없으면 최근 가입 순").containsExactly(c, b, a);
        assertThat(memberUuids(all + "&minAge=24&maxAge=30")).containsExactly(b, a);
        assertThat(memberUuids(all + "&minAge=25")).containsExactly(c, b);
        assertThat(memberUuids(all + "&maxAge=23")).isEmpty();
        assertThat(memberUuids(all + jeju)).containsExactly(c, b);
        assertThat(memberUuids(all + "&reported=true")).containsExactly(c, b);
        assertThat(memberUuids(all + "&reported=false")).containsExactly(a);
        assertThat(memberUuids(all + "&lastLoginTo=2026-11-30")).as("끝 날짜 포함, 로그인한 적 없으면 빠진다").containsExactly(a);
        assertThat(memberUuids(all + "&lastLoginFrom=2026-12-01")).containsExactly(b);
        assertThat(memberUuids(all + jeju + "&reported=true&maxAge=30&lastLoginFrom=2026-12-01")).containsExactly(b);
        assertThat(memberUuids(all + "&sort=REPORT_COUNT")).containsExactly(c, b, a);
        assertThat(memberUuids(all + "&sort=LAST_LOGIN")).as("로그인한 적 없는 회원은 맨 뒤").containsExactly(b, a, c);
        assertThat(asManager("GET", "/v1/admin/members?sort=nickname", null).status()).isEqualTo(400);
    }

    @Autowired
    com.nova.anonymousplanet.auth.service.CityHashInitializer cityHashInitializer;

    @Test
    @DisplayName("신고 증거 보관: 처리 뒤 2년이 지나면 내용·파일·대화를 지우고, 처리 중이거나 유효한 제재가 있으면 남기며, 함께 쓰는 사진은 남고, 서로 다시 소개하지 않는다")
    void purgeReportEvidence() throws Exception {
        Long meId = signupForMatch("retain-me", "01011110951", "F");
        Long otherId = signupForMatch("retain-other", "01011110952", "M");
        Long thirdId = signupForMatch("retain-third", "01011110953", "F");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        introduce(meId, otherId);
        long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", other), meId, me, asMember).body().path("data").path("requestId").asLong();
        assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        Long roomId = jdbc.queryForObject("select max(chat_room_id) from tb_chat_room", Long.class);
        assertThat(sendImage("/v1/chat-rooms/" + roomId, TestImages.png(20, 10), otherId, other).status()).isEqualTo(200);
        String chatImage = jdbc.queryForObject("select image_key from tb_chat_message where chat_room_id = ?", String.class, roomId);

        // 1. 확정해서 제재한 신고  2. 상대가 한 신고(처리 전 → 기각)  3. 대화 없는 신고(기각)
        assertThat(report(other, meId, me).status()).isEqualTo(200);
        long sanctionId = confirmThreat(other).path("sanctionId").asLong();
        long accepted = jdbc.queryForObject("select report_id from tb_user_sanction where sanction_id = ?", Long.class, sanctionId);
        assertThat(report(me, otherId, other).status()).isEqualTo(200);
        long open = jdbc.queryForObject("select max(report_id) from tb_user_report", Long.class);
        assertThat(report(other, thirdId, uuidOf(thirdId)).status()).isEqualTo(200);
        long rejected = jdbc.queryForObject("select max(report_id) from tb_user_report", Long.class);
        assertThat(asManager("POST", "/v1/admin/reports/" + rejected + "/handle", Map.of("accepted", false, "memo", "근거 없음")).status()).isEqualTo(200);
        List<String> rejectedFiles = jdbc.queryForList("select storage_key from tb_user_report_file where report_id = ?", String.class, rejected);
        assertThat(rejectedFiles).hasSize(2);

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime old = now.minusYears(2).minusDays(1);
        jdbc.update("update tb_user_report set handled_at = ? where report_id = ?", now.minusYears(2).plusDays(1), rejected);
        jdbc.update("update tb_user_report set created_at = ? where report_id = ?", old, open);
        reportEvidenceCleaner.purgeExpired();
        assertThat(purged(rejected)).as("2년 전에는 그대로").isFalse();

        jdbc.update("update tb_user_report set handled_at = ? where report_id = ?", old, rejected);
        jdbc.update("update tb_user_report set handled_at = ?, confirmed_at = ? where report_id = ?", old, old, accepted);
        reportEvidenceCleaner.purgeExpired();
        assertThat(purged(rejected)).isTrue();
        assertThat(purged(open)).as("처리하지 않은 신고").isFalse();
        assertThat(purged(accepted)).as("제재 점수가 유효하다").isFalse();
        assertThat(count("select count(*) from tb_user_report_file where report_id = ?", rejected)).isZero();
        rejectedFiles.forEach(key -> assertThat(fileStorage.load(key)).isEmpty());
        JsonNode detail = asManager("GET", "/v1/admin/reports/" + rejected, null).body().path("data");
        assertThat(detail.path("evidencePurgedAt").asString()).as("상세: %s", detail).isNotEmpty();
        assertThat(detail.path("description").isNull()).isTrue();
        assertThat(detail.path("handledMemo").asString()).as("처리 결과는 남는다").isEqualTo("근거 없음");
        assertThat(detail.path("summary").path("reporter").path("userUuid").asString()).isEqualTo(uuidOf(thirdId));

        // 영구 정지와 영구 정지 검토는 2년이 지나도 근거를 남긴다
        for (String type : List.of("PERMANENT", "PERMANENT_REVIEW")) {
            jdbc.update("update tb_user_sanction set started_at = ?, type_code = ? where sanction_id = ?", old, type, sanctionId);
            reportEvidenceCleaner.purgeExpired();
            assertThat(purged(accepted)).as(type).isFalse();
        }
        jdbc.update("update tb_user_sanction set type_code = 'SUSPENSION' where sanction_id = ?", sanctionId);
        reportEvidenceCleaner.purgeExpired();
        assertThat(purged(accepted)).isTrue();
        assertThat(count("select count(*) from tb_user_report_message where report_id = ?", accepted)).isZero();
        assertThat(fileStorage.load(chatImage)).as("채팅방과 다른 신고가 쓰는 사진").isPresent();

        // 채팅방도 사라지고 마지막 신고까지 지우면 사진 파일도 지워진다
        jdbc.update("delete from tb_chat_message where chat_room_id = ?", roomId);
        assertThat(asManager("POST", "/v1/admin/reports/" + open + "/handle", Map.of("accepted", false, "memo", "근거 없음")).status()).isEqualTo(200);
        jdbc.update("update tb_user_report set handled_at = ? where report_id = ?", old, open);
        reportEvidenceCleaner.purgeExpired();
        assertThat(purged(open)).isTrue();
        assertThat(fileStorage.load(chatImage)).isEmpty();
        assertThat(asManager("GET", "/v1/admin/reports/" + open + "/messages", null).body().path("data").size()).isZero();
        assertThat(count("select count(*) from tb_user_report where reporter_user_id = ? and reported_user_id = ?", meId, otherId)).as("다시 소개하지 않을 회원 번호").isEqualTo(1);
        assertThat(asUser("GET", "/v1/recommendations/" + other, null, meId, me, asMember).status()).isEqualTo(404);
    }

    private boolean purged(long reportId) {
        return count("select count(*) from tb_user_report where report_id = ? and evidence_purged_at is not null", reportId) == 1;
    }

    @Autowired
    com.nova.anonymousplanet.auth.member.service.ReportEvidenceCleaner reportEvidenceCleaner;

    /** 이미지와 음성 파일을 붙여 신고한다 */
    private Result report(String targetUuid, Long userId, String userUuid) throws Exception {
        return report(targetUuid, userId, userUuid, "NORMAL");
    }

    private Result report(String targetUuid, Long userId, String userUuid, String userStatus) throws Exception {
        String boundary = "nova-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (var field : Map.of("reportedUserUuid", targetUuid, "reasonCode", "ABUSE", "description", "욕설 & <b>\n둘째 줄").entrySet()) {
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
                    + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"files\"; filename=\"대화.png\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(TestImages.png(20, 10));
        body.writeBytes(("\r\n--" + boundary + "\r\nContent-Disposition: form-data; name=\"files\"; filename=\"녹음 & 1.mp3\"\r\n\r\nsound\r\n--"
                + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/reports"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .header("X-User-Role", "ROLE_USER")
                .header("X-User-Status", userStatus)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
    }

    private HttpResponse<byte[]> getReportFile(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", "9001")
                .header("X-User-Uuid", "test-manager")
                .header("X-User-Role", "ROLE_MANAGER")
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        }
    }

    @Test
    @DisplayName("회원 신고: 동시에 신고해도 한 건만 접수되고, 매니저 검토와 다른 관리자의 확정을 거쳐 점수에 따라 경고·정지되며, 취소하거나 기간이 끝나면 다시 로그인된다")
    void reports() throws Exception {
        signupAndActivate("reporter@example.com", "01011110101", "ci-reporter");
        Long reporterId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        String reporterUuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, reporterId);
        signupAndActivate("reported@example.com", "01011110102", "ci-reported");
        String targetUuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = (select max(user_id) from tb_user_profile)", String.class);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");

        List<Integer> statuses;
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(5)) {
            var calls = java.util.stream.IntStream.range(0, 5)
                    .mapToObj(i -> pool.submit(() -> report(targetUuid, reporterId, reporterUuid).status())).toList();
            statuses = new java.util.ArrayList<>();
            for (var call : calls) {
                statuses.add(call.get());
            }
        }
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409, 409, 409);
        assertThat(jdbc.queryForObject("select report_count from tb_user where user_uuid = ?", Integer.class, targetUuid)).isEqualTo(1);

        Result list = asManager("GET", "/v1/admin/reports?status=RECEIVED&reasonCode=ABUSE&reportedUserUuid=" + targetUuid, null);
        assertThat(list.status()).as("목록 응답: %s", list.body()).isEqualTo(200);
        assertThat(list.body().path("data").path("totalElements").asInt()).isEqualTo(1);
        JsonNode row = list.body().path("data").path("content").get(0);
        assertThat(row.path("reporter").path("userUuid").asString()).isEqualTo(reporterUuid);
        assertThat(row.path("reported").path("reportCount").asInt()).isEqualTo(1);
        assertThat(asManager("GET", "/v1/admin/reports?status=REJECTED&reportedUserUuid=" + targetUuid, null)
                .body().path("data").path("totalElements").asInt()).isZero();

        String path = "/v1/admin/reports/" + row.path("reportId").asLong();
        assertThat(asManager("GET", path, null).body().path("data").path("description").asString()).isEqualTo("욕설 & <b>\n둘째 줄");
        assertThat(asUser("GET", path, null, reporterId, reporterUuid, asMember).status()).as("회원은 볼 수 없다").isEqualTo(403);
        JsonNode reportFiles = asManager("GET", path, null).body().path("data").path("files");
        assertThat(jdbc.queryForObject("select count(*) from tb_user_report_file f join tb_user_report r on r.report_id = f.report_id"
                + " join tb_user u on u.user_id = r.reported_user_id where u.user_uuid = ?", Integer.class, targetUuid)).as("거절된 신고의 파일은 남지 않는다").isEqualTo(2);
        assertThat(reportFiles.get(0).path("image").asBoolean()).isTrue();
        assertThat(reportFiles.get(1).path("image").asBoolean()).isFalse();
        assertThat(reportFiles.get(1).path("fileName").asString()).isEqualTo("녹음 & 1.mp3");
        String fileUrl = reportFiles.get(1).path("url").asString().substring("/api/auth".length());
        assertThat(asUser("GET", fileUrl, null, reporterId, reporterUuid, asMember).status()).as("회원은 파일도 볼 수 없다").isEqualTo(403);
        assertThat(getReportFile(fileUrl).body()).isEqualTo("sound".getBytes(StandardCharsets.UTF_8));
        assertThat(getReportFile(path + "/files/999999").statusCode()).isEqualTo(404);
        Result handled = asManager("POST", path + "/handle", Map.of("accepted", true, "memo", "확인함", "violationCode", "ABUSE"));
        assertThat(handled.status()).as("처리 응답: %s", handled.body()).isEqualTo(200);
        assertThat(handled.body().path("data").path("summary").path("status").asString()).isEqualTo("REVIEWED");
        assertThat(asManager("POST", path + "/handle", Map.of("accepted", false, "memo", "다시")).code()).isEqualTo("AUTH-409-10");
        assertThat(asManager("POST", path + "/confirm", Map.of("approved", true, "memo", "확정")).status()).as("매니저는 확정 불가").isEqualTo(403);
        Result confirmed = asAdmin("POST", path + "/confirm", Map.of("approved", true, "memo", "확정"));
        assertThat(confirmed.status()).as("확정 응답: %s", confirmed.body()).isEqualTo(200);
        assertThat(confirmed.body().path("data").path("summary").path("status").asString()).isEqualTo("ACCEPTED");
        assertThat(confirmed.body().path("data").path("sanction").path("type").asString()).isEqualTo("WARNING");
        assertThat(confirmed.body().path("data").path("currentPoints").asInt()).isEqualTo(1);
        assertThat(login("reported@example.com", "phone").status()).as("경고는 정지되지 않는다").isEqualTo(200);

        assertThat(report(targetUuid, reporterId, reporterUuid).status()).as("처리 뒤 다시 신고").isEqualTo(200);
        assertThat(jdbc.queryForObject("select report_count from tb_user where user_uuid = ?", Integer.class, targetUuid)).isEqualTo(2);

        // 위협(3점)이 확정되면 합계 4점으로 15일 정지, 취소하면 바로 풀린다
        JsonNode sanction = confirmThreat(targetUuid);
        assertThat(sanction.path("type").asString()).isEqualTo("SUSPENSION");
        assertThat(sanction.path("totalPoints").asInt()).isEqualTo(4);
        Result blocked = login("reported@example.com", "phone");
        assertThat(blocked.code()).isEqualTo("AUTH-403-06");
        assertThat(blocked.body().toString()).contains("까지 이용이 정지된 회원입니다. 사유: 위협");
        String cancelPath = "/v1/admin/sanctions/" + sanction.path("sanctionId").asLong() + "/cancel";
        Result cancelled = asAdmin("POST", cancelPath, Map.of("reason", "잘못 판단함"));
        assertThat(cancelled.status()).as("취소 응답: %s", cancelled.body()).isEqualTo(200);
        assertThat(asAdmin("POST", cancelPath, Map.of("reason", "다시")).code()).isEqualTo("AUTH-409-12");
        assertThat(login("reported@example.com", "phone").status()).as("취소 뒤").isEqualTo(200);

        // 기간이 끝나면 로그인할 때 풀린다
        assertThat(report(targetUuid, reporterId, reporterUuid).status()).isEqualTo(200);
        assertThat(confirmThreat(targetUuid).path("totalPoints").asInt()).as("취소한 점수는 세지 않는다").isEqualTo(4);
        assertThat(login("reported@example.com", "phone").code()).isEqualTo("AUTH-403-06");
        updateAccount("update tb_user set suspended_until = ? where user_uuid = ?", java.time.LocalDateTime.now().minusDays(1), targetUuid);
        assertThat(login("reported@example.com", "phone").status()).as("기간이 끝난 뒤").isEqualTo(200);
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_uuid = ?", String.class, targetUuid)).isEqualTo("NORMAL");

        Long targetId = jdbc.queryForObject("select user_id from tb_user where user_uuid = ?", Long.class, targetUuid);
        Result mine = asUser("GET", "/v1/members/me/sanctions", null, targetId, targetUuid, asMember);
        assertThat(mine.body().path("data").path("sanctions").size()).as("취소한 것은 뺀다: %s", mine.body()).isEqualTo(2);
        assertThat(asManager("GET", "/v1/admin/sanctions?userUuid=" + targetUuid, null).body().path("data").path("totalElements").asInt()).isEqualTo(3);

        // 매시간 도는 작업도 기간이 끝난 정지만 푼다
        updateAccount("update tb_user set status_code = 'SUSPENDED', suspended_until = ? where user_id = ?", java.time.LocalDateTime.now().minusDays(1), targetId);
        updateAccount("update tb_user set status_code = 'SUSPENDED', suspended_until = null where user_id = ?", reporterId);
        userSuspensionService.releaseExpired();
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, targetId)).isEqualTo("NORMAL");
        assertThat(jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, reporterId)).isEqualTo("SUSPENDED");
    }

    @Autowired
    com.nova.anonymousplanet.auth.service.UserSuspensionService userSuspensionService;

    /** 접수된 신고를 위협으로 검토하고 확정한 뒤 받은 제재 */
    private JsonNode confirmThreat(String targetUuid) throws Exception {
        long reportId = asManager("GET", "/v1/admin/reports?status=RECEIVED&reportedUserUuid=" + targetUuid, null)
                .body().path("data").path("content").get(0).path("reportId").asLong();
        String path = "/v1/admin/reports/" + reportId;
        assertThat(asManager("POST", path + "/handle", Map.of("accepted", true, "memo", "근거", "violationCode", "THREAT")).status()).isEqualTo(200);
        Result confirmed = asAdmin("POST", path + "/confirm", Map.of("approved", true, "memo", "확정"));
        assertThat(confirmed.status()).as("확정 응답: %s", confirmed.body()).isEqualTo(200);
        return confirmed.body().path("data").path("sanction");
    }

    /** 가입시키고 회원 번호를 돌려준다. 사는 곳·나이·관심사가 다른 테스트의 회원과 겹치지 않는다 */
    private Long signupForMatch(String key, String phone, String gender) throws Exception {
        Map<String, Object> body = signupBody(key + "@example.com", phone, "ci-" + key);
        body.putAll(Map.of("gender", gender, "birthDate", "1980-05-05", "city", "제주", "district", "서귀포시",
                "hobbies", List.of("WINE", "ART", "PET", "GAME")));
        Result result = signup(body);
        assertThat(result.status()).as("가입 응답: %s", result.body()).isEqualTo(200);
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        fillPhotosAndPreference(userId);
        jdbc.update("update tb_user_profile set dating_enabled_yn = 'Y' where user_id = ?", userId);
        return userId;
    }

    /** 가입할 때 받지 않는 소개팅/맞선 필수 항목: 사진 3장(첫 장이 증명사진)과 이상형(모두 상관없음) */
    private void fillPhotosAndPreference(Long userId) throws Exception {
        String uuid = uuidOf(userId);
        jdbc.update("delete from tb_profile_image where user_id = ?", userId); // 가입할 때 올린 사진
        for (int i = 1; i <= 3; i++) {
            jdbc.update("insert into tb_profile_image (user_id, imageUrl, isMain, id_photo_yn, sortOrder) values (?, ?, ?, ?, ?)",
                    userId, uuid + "/" + UUID.randomUUID() + ".jpg", i == 1 ? "Y" : "N", i == 1 ? "Y" : "N", i);
        }
        assertThat(asUser("PUT", "/v1/members/me/preference", Map.of(), userId, uuid, Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("수동 매칭: 관리자가 고른 두 회원에게 서로 소개되고, 자동 소개는 줄지 않으며, 동시에 눌러도 한 번만 되고, 결과와 통계에 나온다")
    void manualMatching() throws Exception {
        Long meId = signupForMatch("manual-me", "01011110975", "F");
        Long targetId = signupForMatch("manual-target", "01011110976", "M");
        Long halfId = signupForMatch("manual-half", "01011110977", "M");
        Long blockedId = signupForMatch("manual-blocked", "01011110978", "M");
        String me = uuidOf(meId);
        String target = uuidOf(targetId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String candidates = "/v1/admin/members/" + me + "/matching-candidates?size=100";
        String matchings = "/v1/admin/manual-matchings";
        Map<String, Object> request = Map.of("userUuid", me, "targetUserUuid", target, "reason", "취미 & 지역이 같음");
        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", me), blockedId, uuidOf(blockedId), asMember).status()).isEqualTo(200);
        introduce(meId, halfId);

        // 후보
        assertThat(asAnalyst(candidates).status()).isEqualTo(403);
        assertThat(asManager("GET", candidates, null).status()).as("매니저는 쓸 수 없다").isEqualTo(403);
        assertThat(asManager("POST", matchings, request).status()).isEqualTo(403);
        assertThat(asManager("GET", matchings, null).status()).isEqualTo(403);
        assertThat(asUser("GET", candidates, null, meId, me, asMember).status()).isEqualTo(403);
        Result found = asAdmin("GET", candidates, null);
        assertThat(found.status()).as("후보 응답: %s", found.body()).isEqualTo(200);
        assertThat(found.body().toString()).contains(target, uuidOf(halfId)).doesNotContain(uuidOf(blockedId), "\"" + me + "\"");
        JsonNode first = found.body().path("data").path("content").get(0);
        assertThat(first.path("score").path("total").asInt()).as("점수가 높은 회원부터").isEqualTo(100);
        assertThat(first.path("city").asString()).isEqualTo("제주");
        for (JsonNode row : found.body().path("data").path("content")) {
            if (row.path("userUuid").asString().equals(target)) {
                assertThat(row.path("introduced").asBoolean()).isFalse();
            }
            if (row.path("userUuid").asString().equals(uuidOf(halfId))) {
                assertThat(row.path("introduced").asBoolean()).as("한쪽에게만 소개된 회원").isTrue();
            }
        }

        // 두 관리자가 서로 반대쪽에서 동시에 눌러도 한 번만 이어진다
        assertThat(together(List.of(
                () -> asAdmin("POST", matchings, request),
                () -> asAdmin("POST", matchings, Map.of("userUuid", target, "targetUserUuid", me, "reason", "반대쪽")))))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(asAdmin("POST", matchings, request).code()).as("이미 서로 소개됨").isEqualTo("AUTH-409-25");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", me, "reason", "나")).code()).isEqualTo("AUTH-409-25");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", uuidOf(blockedId), "reason", "차단")).code()).isEqualTo("AUTH-409-25");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", "none", "reason", "없음")).status()).isEqualTo(404);
        updateAccount("update tb_user set status_code = 'SUSPENDED' where user_id = ?", blockedId);
        assertThat(asAdmin("GET", "/v1/admin/members/" + uuidOf(blockedId) + "/matching-candidates", null).code()).as("정지 회원").isEqualTo("AUTH-409-24");
        assertThat(jdbc.queryForObject("select max(reason) from tb_manual_matching where ? in (user1_id, user2_id)", String.class, meId))
                .as("암호화").doesNotContain("취미", "반대쪽");

        // 한쪽에게 이미 소개된 회원은 다른 쪽에만 소개된다
        Result half = asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", uuidOf(halfId), "reason", "<b>한쪽</b> & 이유"));
        assertThat(half.status()).as("소개 응답: %s", half.body()).isEqualTo(200);
        assertThat(half.body().path("data").path("reason").asString()).as("원래 글자 그대로").isEqualTo("<b>한쪽</b> & 이유");
        assertThat(half.body().path("data").path("members").get(0).path("introduced").asBoolean()).isFalse();
        assertThat(half.body().path("data").path("members").get(1).path("introduced").asBoolean()).isTrue();

        // 회원: 자동 소개 3명 뒤에 붙고, 알림이 오고, 프로필을 볼 수 있다
        JsonNode cards = asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data");
        assertThat(cards.size()).as("자동 3명 + 수동 1명: %s", cards).isEqualTo(4);
        assertThat(cards.get(3).path("userUuid").asString()).isEqualTo(target);
        Result notifications = asUser("GET", "/v1/notifications", null, targetId, target, asMember);
        JsonNode notice = notifications.body().path("data").path("notifications").get(0);
        assertThat(notice.path("type").asString()).isEqualTo("NEW_RECOMMENDATION");
        assertThat(notice.path("member").path("userUuid").asString()).isEqualTo(me);
        assertThat(notifications.body().toString()).as("관리자가 골랐다는 사실과 이유는 알리지 않는다").doesNotContain("지역이 같음", "반대쪽", "anual");
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, targetId, target, asMember).status()).isEqualTo(200);
        assertThat(asUser("POST", "/v1/friend-requests", Map.of("userUuid", me), targetId, target, asMember).status()).isEqualTo(200);

        // 기록과 통계
        assertThat(asAnalyst(matchings).status()).isEqualTo(403);
        JsonNode rows = asAdmin("GET", matchings, null).body().path("data").path("content");
        assertThat(rows.get(0).path("manualMatchingId").asLong()).isEqualTo(half.body().path("data").path("manualMatchingId").asLong());
        for (JsonNode member : rows.get(1).path("members")) {
            boolean isTarget = member.path("userUuid").asString().equals(target);
            assertThat(member.path("introduced").asBoolean()).isTrue();
            assertThat(member.path("viewed").asBoolean()).isEqualTo(isTarget);
            assertThat(member.path("requested").asBoolean()).isEqualTo(isTarget);
        }
        assertThat(rows.get(1).path("friends").asBoolean()).isFalse();
        JsonNode statistics = asAnalyst("/v1/admin/statistics/matching?days=7").body().path("data");
        long manual = count("select count(*) from tb_user_recommendation where manual_matching_id is not null");
        assertThat(manual).isEqualTo(3);
        assertThat(statistics.path("manualRecommendations").path("total").asLong()).isEqualTo(manual);
        assertThat(statistics.path("manualRecommendations").path("requested").asLong()).isEqualTo(1);
        long counted = 0;
        for (JsonNode row : asAnalyst("/v1/admin/statistics/matching/weights?days=7").body().path("data")) {
            counted += row.path("recommendations").asLong();
        }
        assertThat(counted).as("비율별 결과는 자동 소개만").isEqualTo(statistics.path("recommendations").path("total").asLong());

        // 탈퇴하고 6개월이 지나면 이유만 지운다
        updateAccount("update tb_user set status_code = 'WITHDRAWN', withdrawn_at = ? where user_id = ?", java.time.LocalDateTime.now().minusMonths(7), halfId);
        withdrawnMemberCleaner.purgeExpired();
        rows = asAdmin("GET", matchings, null).body().path("data").path("content");
        assertThat(rows.get(0).path("reason").isNull()).isTrue();
        assertThat(rows.get(0).path("members").get(1).path("nickname").isNull()).isTrue();
        assertThat(rows.get(1).path("reason").asString()).isNotBlank();
    }

    @Test
    @DisplayName("회원 소개: 동시에 불러도 같은 이성 3명이 나오고, 소개된 회원의 프로필만 보이며, 차단하거나 신고하면 서로 사라진다")
    void recommendations() throws Exception {
        Long meId = signupForMatch("match-me", "01011110301", "F");
        Long bestId = signupForMatch("match-best-1", "01011110302", "M");
        signupForMatch("match-best-2", "01011110303", "M");
        signupForMatch("match-best-3", "01011110304", "M");
        Long sameGenderId = signupForMatch("match-same-gender", "01011110305", "F");
        String me = uuidOf(meId);
        String sameGender = uuidOf(sameGenderId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");

        List<String> bodies = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(5)) {
            var calls = java.util.stream.IntStream.range(0, 5)
                    .mapToObj(i -> pool.submit(() -> asUser("GET", "/v1/recommendations", null, meId, me, asMember))).toList();
            for (var call : calls) {
                assertThat(call.get().status()).as("소개 응답: %s", call.get().body()).isEqualTo(200);
                bodies.add(call.get().body().path("data").toString());
            }
        }
        assertThat(bodies).as("모두 같은 3명").containsOnly(bodies.getFirst());
        assertThat(jdbc.queryForObject("select count(*) from tb_user_recommendation where user_id = ?", Integer.class, meId)).isEqualTo(3);
        assertThat(jdbc.queryForList("select p.gender from tb_user_recommendation r join tb_user_profile p on p.user_id = r.target_user_id where r.user_id = ?",
                String.class, meId)).containsOnly("M");

        JsonNode first = JSON.readTree(bodies.getFirst()).get(0);
        assertThat(first.path("score").asInt()).as("모두 같은 회원이 먼저").isEqualTo(100);
        assertThat(first.path("commonHobbies").size()).isEqualTo(4);
        assertThat(first.path("city").asString()).isEqualTo("제주");
        String target = first.path("userUuid").asString();
        Long targetId = jdbc.queryForObject("select user_id from tb_user where user_uuid = ?", Long.class, target);
        assertThat(targetId).isBetween(bestId, bestId + 2);

        String path = "/v1/recommendations/";
        Result profile = asUser("GET", path + target, null, meId, me, asMember);
        assertThat(profile.status()).as("프로필 응답: %s", profile.body()).isEqualTo(200);
        assertThat(profile.body().path("data").path("introductions").size()).isEqualTo(2);
        assertThat(profile.body().toString()).as("실명·구/군·생년월일·점수 내역은 없다")
                .doesNotContain("홍길동", "서귀포시", "1980-05-05", "regionScore");
        assertThat(jdbc.queryForObject("select count(*) from tb_user_recommendation where user_id = ? and viewed_at is not null", Integer.class, meId)).isEqualTo(1);
        assertThat(asUser("GET", path + sameGender, null, meId, me, asMember).status()).as("소개되지 않은 회원").isEqualTo(404);
        assertThat(asUser("GET", path + me, null, targetId, target, asMember).status()).as("상대에게는 내가 소개되지 않았다").isEqualTo(404);

        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", target), meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/blocks", null, meId, me, asMember).body().path("data").get(0).path("userUuid").asString()).isEqualTo(target);
        assertThat(asUser("GET", path + target, null, meId, me, asMember).status()).as("차단하면 볼 수 없다").isEqualTo(404);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("다시 채우지 않는다").isEqualTo(2);
        Result theirs = asUser("GET", "/v1/recommendations", null, targetId, target, asMember);
        assertThat(theirs.body().path("data").toString()).as("차단당한 쪽에도 소개되지 않는다").contains(sameGender).doesNotContain(me);
        assertThat(asUser("DELETE", "/v1/blocks/" + target, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", path + target, null, meId, me, asMember).status()).as("풀면 다시 보인다").isEqualTo(200);

        // 신고한 사이는 양쪽 모두에게 보이지 않고, 기각되거나 오래 지나도 다시 소개하지 않는다
        String myCards = asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").toString();
        assertThat(myCards).contains(target);
        jdbc.update("insert into tb_user_report (reporter_user_id, reported_user_id, reason_code, status_code, created_at) values (?, ?, 'SPAM', 'REJECTED', ?)",
                meId, targetId, java.time.LocalDateTime.now().minusYears(5));
        assertThat(asUser("GET", path + target, null, meId, me, asMember).status()).as("신고한 상대").isEqualTo(404);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").toString()).doesNotContain(target);
        jdbc.update("delete from tb_user_recommendation where user_id in (?, ?)", meId, targetId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").toString())
                .as("신고한 쪽에 다시 소개하지 않는다").doesNotContain(target);
        assertThat(asUser("GET", "/v1/recommendations", null, targetId, target, asMember).body().path("data").toString())
                .as("신고당한 쪽에도 소개하지 않는다").contains(sameGender).doesNotContain(me);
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

    @Test
    @DisplayName("이상형: 저장한 값을 다시 읽고, 나이가 맞지 않는 회원은 소개하지 않으며, 지우면 다시 소개한다")
    void preference() throws Exception {
        Long meId = signupForMatch("ideal-me", "01011110601", "F");
        Long youngId = signupForMatch("ideal-young", "01011110602", "M");
        signupForMatch("ideal-old-1", "01011110603", "M");
        signupForMatch("ideal-old-2", "01011110604", "M");
        String me = uuidOf(meId);
        String young = uuidOf(youngId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String api = "/v1/members/me/preference";
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        // 오늘 만 21세가 된 회원은 이 회원뿐이다. 나이만 바꿔서 서비스는 나와 같은 맞선이다
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", today.minusYears(21), youngId);

        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").path("cities").size()).isZero();
        assertThat(asUser("PUT", api, Map.of("minAge", 30, "maxAge", 20), meId, me, asMember).status()).as("거꾸로 된 나이").isEqualTo(400);
        assertThat(asUser("PUT", api, Map.of("mbtis", List.of("NOPE")), meId, me, asMember).status()).as("없는 코드").isEqualTo(400);
        assertThat(asUser("PUT", api, Map.of("minAge", 22, "maxAge", 22, "cities", List.of("제주")), meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("22세는 없다").isZero();

        Result saved = asUser("PUT", api, Map.of("minAge", 21, "maxAge", 21, "cities", List.of("서울", "제주"), "mbtis", List.of("INFP"), "smoker", "N"), meId, me, asMember);
        assertThat(saved.status()).as("변경 응답: %s", saved.body()).isEqualTo(200);
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").toString()).contains("21", "서울", "제주", "INFP");
        JsonNode cards = asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data");
        assertThat(cards.size()).as("소개: %s", cards).isEqualTo(1);
        assertThat(cards.get(0).path("userUuid").asString()).isEqualTo(young);

        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id = ?", youngId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("소개팅 회원은 맞선 회원에게 소개하지 않는다").isZero();

        assertThat(asUser("PUT", api, Map.of(), meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("제한을 풀면 다른 회원도").isEqualTo(3);
    }

    @Test
    @DisplayName("모드: 새 회원은 친구찾기만 켜져 있고, 소개팅/맞선을 켠 회원끼리만 소개되며, 관리자 검색과 통계도 켠 회원만 센다")
    void memberModes() throws Exception {
        String count = "select count(*) from tb_user_profile p join tb_user u on u.user_id = p.user_id where p.service_mode_code = 'MATCH' and p.dating_enabled_yn = 'Y' and u.role_code = 'ROLE_USER' and u.status_code <> 'WITHDRAWN'";
        Map<String, Object> other = signupBody("mode-other@example.com", "01011110984", "ci-mode-other");
        other.put("gender", "O");
        assertThat(signup(other).status()).as("성별 기타는 가입할 수 없다").isEqualTo(400);

        Long meId = signupForMatch("mode-me", "01011110985", "F");
        Long targetId = signupForMatch("mode-target", "01011110986", "M");
        signupAndActivate("mode-friend@example.com", "01011110987", "ci-mode-friend");
        Long friendOnlyId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        String friendOnly = uuidOf(friendOnlyId);
        String api = "/v1/members/me/modes";
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        for (Long id : List.of(meId, targetId, friendOnlyId)) { // 다른 테스트의 회원과 섞이지 않는 나이
            jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).minusYears(48).minusDays(1), id);
        }
        assertThat(asUser("PUT", "/v1/members/me/preference", Map.of("minAge", 48, "maxAge", 48), meId, uuidOf(meId), asMember).status()).isEqualTo(200);

        JsonNode modes = asUser("GET", api, null, friendOnlyId, friendOnly, asMember).body().path("data");
        assertThat(modes.path("friendEnabled").asBoolean()).isTrue();
        assertThat(modes.path("datingEnabled").asBoolean()).isFalse();
        assertThat(asUser("GET", "/v1/recommendations", null, friendOnlyId, friendOnly, asMember).body().path("data").size()).as("켜지 않은 회원은 소개받지 않는다").isZero();
        Result recommended = asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), asMember);
        JsonNode cards = recommended.body().path("data");
        assertThat(cards.toString()).as("진단: status=%s body=%s target=%s profiles=%s", recommended.status(), recommended.body(), targetId,
                        jdbc.queryForList("select user_id, gender, service_mode_code, dating_enabled_yn, account_status_code, birthDate from tb_user_profile where user_id in (?, ?)", meId, targetId))
                .contains(uuidOf(targetId)).doesNotContain(friendOnly);

        assertThat(modes.path("requirements").toString()).isEqualTo("[{\"serviceMode\":\"MATCH\",\"missingItems\":[\"PHOTO\",\"ID_PHOTO\",\"PREFERENCE\"]}]");
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).code()).as("사진과 이상형이 없다").isEqualTo("AUTH-400-25");
        jdbc.update("update tb_user_profile set gender = 'O' where user_id = ?", friendOnlyId);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).code()).as("전에 기타로 가입한 회원은 친구찾기만").isEqualTo("AUTH-400-24");
        jdbc.update("update tb_user_profile set gender = 'M' where user_id = ?", friendOnlyId);
        fillPhotosAndPreference(friendOnlyId);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).body().path("data").path("serviceMode").asString()).isEqualTo("MATCH");
        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), asMember).body().path("data").toString()).contains(uuidOf(targetId), friendOnly);

        String search = "/v1/admin/members?size=100&serviceMode=MATCH&minAge=48&maxAge=48";
        assertThat(asAdmin("GET", search, null).body().path("data").toString()).contains(uuidOf(targetId), friendOnly);
        assertThat(asUser("PUT", api + "/FRIEND", Map.of("enabled", false), targetId, uuidOf(targetId), asMember).status()).isEqualTo(200);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", false), targetId, uuidOf(targetId), asMember).code()).as("마지막 모드").isEqualTo("AUTH-400-26");
        assertThat(asUser("PUT", api + "/FRIEND", Map.of("enabled", true), targetId, uuidOf(targetId), asMember).status()).isEqualTo(200);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", false), targetId, uuidOf(targetId), asMember).status()).isEqualTo(200);
        assertThat(asAdmin("GET", search, null).body().path("data").toString()).contains(friendOnly).doesNotContain(uuidOf(targetId));
        // 관리자 회원 구분: 일반회원·소개팅·맞선은 겹치지 않고, 맞선 회원은 관리자 이상에게만 나온다
        String members = "/v1/admin/members?size=100&minAge=48&maxAge=48";
        assertThat(asManager("GET", members + "&memberType=GENERAL", null).body().path("data").toString()).contains(uuidOf(targetId)).doesNotContain(friendOnly);
        assertThat(asAdmin("GET", members + "&memberType=MATCH", null).body().path("data").toString()).contains(friendOnly).doesNotContain(uuidOf(targetId));
        assertThat(asAdmin("GET", members + "&memberType=DATE", null).body().path("data").toString()).doesNotContain(friendOnly, uuidOf(targetId));
        assertThat(asManager("GET", members + "&memberType=MATCH", null).status()).isEqualTo(403);
        assertThat(asManager("GET", search, null).status()).isEqualTo(403);
        assertThat(asManager("GET", members, null).body().path("data").toString()).contains(uuidOf(targetId)).doesNotContain(friendOnly);
        assertThat(asAdmin("GET", members, null).body().path("data").toString()).contains(uuidOf(targetId), friendOnly);
        jdbc.update("update tb_user_profile set service_mode_code = 'NONE' where user_id = ?", targetId);
        assertThat(asAdmin("GET", members + "&memberType=GENERAL", null).body().path("data").toString()).as("가입 승인 대기").doesNotContain(uuidOf(targetId));
        jdbc.update("update tb_user_profile set service_mode_code = 'MATCH' where user_id = ?", targetId);

        JsonNode counts = asManager("GET", "/v1/admin/statistics/members", null).body().path("data").path("serviceModes");
        for (JsonNode row : counts) {
            if (row.path("code").asString().equals("MATCH")) {
                assertThat(row.path("count").asLong()).isEqualTo(jdbc.queryForObject(count, Long.class));
            }
        }
        assertThat(counts.toString()).contains("\"DATE\"").doesNotContain("UNKNOWN");
    }

    @Test
    @DisplayName("필수 항목: 하나라도 모자라면 소개하지 않고, 소개할 회원을 찾는 조건이 모자란 항목 계산과 항목마다 같다")
    void datingItems() throws Exception {
        Long meId = signupForMatch("item-me", "01011110988", "F");
        Long targetId = signupForMatch("item-target", "01011110989", "M");
        var items = beanFactory.getBean(com.nova.anonymousplanet.auth.member.service.DatingItemService.class);
        var profiles = beanFactory.getBean(com.nova.anonymousplanet.auth.member.repository.UserProfileRepository.class);
        Map<String, String> sqls = new java.util.LinkedHashMap<>(Map.of(
                "PHOTO", "delete from tb_profile_image where sortOrder = 3 and user_id = ?",
                "ID_PHOTO", "update tb_profile_image set id_photo_yn = 'N' where user_id = ?",
                "HOBBY", "delete from tb_user_hobby where user_id = ?",
                "INTRODUCTION", "delete from tb_user_introduction where user_id = ?",
                "PREFERENCE", "delete from tb_user_ideal where user_id = ?"));
        Map.ofEntries(Map.entry("JOB", "jobCategory"), Map.entry("SMOKING", "isSmoker"), Map.entry("DRINKING", "isDrinker"),
                Map.entry("EDUCATION", "educationLevel"), Map.entry("INCOME", "income_range"), Map.entry("BODY_TYPE", "body_type"),
                Map.entry("RELIGION", "religion"), Map.entry("MARITAL_STATUS", "marital_status"), Map.entry("CHILDREN", "has_children"),
                Map.entry("MARRIAGE_PLAN", "marriage_plan"), Map.entry("SIBLING", "sibling_order"), Map.entry("MBTI", "mbti"), Map.entry("BLOOD_TYPE", "bloodType"))
                .forEach((item, column) -> sqls.put(item, "update tb_user_profile set " + column + " = null where user_id = ?"));
        sqls.put("없음", "select 1 from tb_user where user_id = ?");
        assertThat(sqls).as("키는 비울 수 없는 칸이다").hasSize(com.nova.anonymousplanet.auth.member.constant.DatingItemCode.values().length);

        sqls.forEach((item, sql) -> new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            boolean complete = item.equals("없음");
            if (!complete) {
                jdbc.update(sql, targetId);
            }
            var target = profiles.findById(targetId).orElseThrow();
            assertThat(items.findMissing(target, target.getServiceMode()).stream().map(Enum::name).toList()).as(item).isEqualTo(complete ? List.of() : List.of(item));
            assertThat(recommendationService.isRecommendable(target)).as(item).isEqualTo(complete);
            assertThat(recommendationService.findManualCandidates(profiles.findById(meId).orElseThrow(), targetId)).as(item).hasSize(complete ? 1 : 0);
        }));

        // 소개팅: 최종 학력·종교는 필수이고 맞선 전용 항목은 비어 있어도 소개한다
        sqls.forEach((item, sql) -> new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id in (?, ?)", meId, targetId);
            if (!item.equals("없음")) {
                jdbc.update(sql, targetId);
            }
            boolean required = !item.equals("없음") && !com.nova.anonymousplanet.auth.member.constant.DatingItemCode.valueOf(item).isMatchOnly();
            var target = profiles.findById(targetId).orElseThrow();
            assertThat(items.findMissing(target, target.getServiceMode()).stream().map(Enum::name).toList()).as("소개팅 " + item).isEqualTo(required ? List.of(item) : List.of());
            assertThat(recommendationService.findManualCandidates(profiles.findById(meId).orElseThrow(), targetId)).as("소개팅 " + item).hasSize(required ? 0 : 1);
        }));

        // 다른 회원의 프로필: 학력·종교는 늘 보이고, 소득·결혼·가족은 둘 다 맞선일 때만 보인다
        introduce(meId, targetId);
        String path = "/v1/recommendations/" + uuidOf(targetId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        JsonNode both = asUser("GET", path, null, meId, uuidOf(meId), asMember).body().path("data");
        assertThat(both.path("educationLevel").asString()).isEqualTo("UNIVERSITY");
        assertThat(both.path("religion").asString()).isNotEmpty();
        assertThat(both.path("matchInfo").path("incomeRange").asString()).isNotEmpty();
        for (Long dateId : List.of(meId, targetId)) {
            jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id = ?", dateId);
            JsonNode profile = asUser("GET", path, null, meId, uuidOf(meId), asMember).body().path("data");
            assertThat(profile.path("educationLevel").asString()).isEqualTo("UNIVERSITY");
            assertThat(profile.hasNonNull("matchInfo")).as("한쪽이 소개팅").isFalse();
            jdbc.update("update tb_user_profile set service_mode_code = 'MATCH' where user_id = ?", dateId);
        }
    }

    @Test
    @DisplayName("친구 요청: 동시에 보내도 한 번, 서로 동시에 보내면 친구, 거절은 드러나지 않고, 차단·신고하면 끝난다")
    void friends() throws Exception {
        Long meId = signupForMatch("friend-me", "01011110401", "F");
        Long otherId = signupForMatch("friend-other", "01011110402", "M");
        Long strangerId = signupForMatch("friend-stranger", "01011110403", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String api = "/v1/friend-requests";

        assertThat(asUser("GET", api, null, meId, me, asMember).status()).as("방향이 없으면 400").isEqualTo(400);
        assertThat(asUser("POST", api, Map.of("userUuid", other), meId, me, asMember).code()).as("소개 전").isEqualTo("AUTH-404-01");
        introduce(meId, otherId);

        List<Integer> statuses = together(List.of(
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409);

        JsonNode received = asUser("GET", api + "?direction=RECEIVED", null, otherId, other, asMember).body().path("data");
        assertThat(received.size()).as("받은 목록: %s", received).isEqualTo(1);
        assertThat(received.get(0).path("member").path("userUuid").asString()).isEqualTo(me);
        assertThat(received.toString()).as("실명·구/군은 없다").doesNotContain("홍길동", "서귀포시");
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, otherId, other, asMember).status()).as("요청을 받으면 프로필을 볼 수 있다").isEqualTo(200);
        String path = api + "/" + received.get(0).path("requestId").asLong();
        assertThat(asUser("POST", path + "/accept", null, strangerId, uuidOf(strangerId), asMember).code()).as("남의 요청").isEqualTo("AUTH-404-06");
        assertThat(asUser("POST", path + "/accept", null, meId, me, asMember).code()).as("보낸 사람").isEqualTo("AUTH-404-06");

        assertThat(asUser("POST", path + "/reject", null, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", api + "?direction=RECEIVED", null, otherId, other, asMember).body().path("data").size()).isZero();
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, otherId, other, asMember).status()).as("거절하면 다시 볼 수 없다").isEqualTo(404);
        assertThat(asUser("GET", api + "?direction=SENT", null, meId, me, asMember).body().path("data").get(0).path("status").asString())
                .as("거절은 드러나지 않는다").isEqualTo("PENDING");

        // 서로 동시에 보내면 하나만 남고 친구가 된다
        jdbc.update("delete from tb_friend_request");
        introduce(otherId, meId);
        assertThat(together(List.of(
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", api, Map.of("userUuid", me), otherId, other, asMember)))).containsOnly(200);
        assertThat(jdbc.queryForList("select status_code from tb_friend_request", String.class)).containsExactly("ACCEPTED");
        assertThat(friendUuids(meId, me)).containsExactly(other);
        assertThat(friendUuids(otherId, other)).containsExactly(me);

        // 정지되면 숨기고 풀리면 다시 보인다
        updateAccount("update tb_user set status_code = 'SUSPENDED' where user_id = ?", otherId);
        assertThat(friendUuids(meId, me)).isEmpty();
        updateAccount("update tb_user set status_code = 'NORMAL' where user_id = ?", otherId);
        assertThat(friendUuids(meId, me)).containsExactly(other);

        // 차단하면 끊기고, 풀어도 되살아나지 않으며, 다시 요청할 수 없다
        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", me), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("DELETE", "/v1/blocks/" + me, null, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(friendUuids(meId, me)).isEmpty();
        assertThat(asUser("POST", api, Map.of("userUuid", other), meId, me, asMember).code()).isEqualTo("AUTH-409-13");

        // 친구를 삭제한다. 다시 삭제해도 그대로 200
        jdbc.update("update tb_friend_request set status_code = 'ACCEPTED'");
        assertThat(asUser("DELETE", "/v1/friends/" + other, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("DELETE", "/v1/friends/" + other, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(friendUuids(otherId, other)).isEmpty();

        // 요청이 오간 사이는 소개 기록이 없어도 다시 소개하지 않는다
        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").toString()).doesNotContain(other);
    }

    @Test
    @DisplayName("모드 구분: 같은 회원과 두 모드에서 따로 친구가 되고, 삭제는 그 모드만, 차단은 모두 끝내며, 친구찾기 친구는 소개와 프로필에 영향을 주지 않는다")
    void friendAndChatByMode() throws Exception {
        Long meId = signupForMatch("mode-split-me", "01011110991", "F");
        Long otherId = signupForMatch("mode-split-other", "01011110992", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String requests = "/v1/friend-requests";
        var profiles = beanFactory.getBean(com.nova.anonymousplanet.auth.member.repository.UserProfileRepository.class);

        java.util.function.Supplier<List<?>> candidates = () -> new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                .execute(tx -> recommendationService.findManualCandidates(profiles.findById(otherId).orElseThrow(), meId));

        // 모임이 없어 친구찾기 요청은 아직 보낼 수 없다. 친구찾기 친구는 DB 에 직접 만든다
        introduce(meId, otherId);
        assertThat(asUser("POST", requests, Map.of("userUuid", other, "mode", "FRIEND"), meId, me, asMember).code()).isEqualTo("AUTH-404-01");
        assertThat(asUser("GET", "/v1/friends?mode=NONE", null, meId, me, asMember).status()).as("없는 모드").isEqualTo(400);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        jdbc.update("insert into tb_friend_request (mode_code, requester_user_id, receiver_user_id, status_code, requested_at, accepted_at) values ('FRIEND', ?, ?, 'ACCEPTED', ?, ?)", meId, otherId, now, now);
        jdbc.update("""
                insert into tb_chat_room (mode_code, user1_id, user2_id, user1_read_message_id, user2_read_message_id, last_message_id, last_active_at)
                values ('FRIEND', ?, ?, 0, 0, 0, ?)
                """, Math.min(meId, otherId), Math.max(meId, otherId), now);
        assertThat(friendUuids(meId, me)).as("모드를 비우면 소개팅/맞선").isEmpty();
        JsonNode friends = asUser("GET", "/v1/friends?mode=FRIEND", null, meId, me, asMember).body().path("data");
        assertThat(friends.size()).isEqualTo(1);
        assertThat(friends.get(0).path("mode").asString()).isEqualTo("FRIEND");

        // 친구찾기 친구만으로는 프로필을 볼 수 없고, 소개에서 빠지지도 않는다
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, otherId, other, asMember).code()).isEqualTo("AUTH-404-01");
        assertThat(count("select count(*) from tb_user_recommendation where user_id = ? and target_user_id = ?", otherId, meId)).isZero();
        assertThat(candidates.get()).as("친구찾기 친구는 소개 후보에 남는다").hasSize(1);

        // 소개팅/맞선에서도 요청해 친구가 되면 채팅방이 하나 더 생긴다
        Result sent = asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember);
        assertThat(sent.status()).as("다른 모드의 친구여도 보낼 수 있다: %s", sent.body()).isEqualTo(200);
        assertThat(candidates.get()).as("소개팅/맞선 요청이 있으면 빠진다").isEmpty();
        assertThat(asUser("GET", requests + "?direction=RECEIVED&mode=FRIEND", null, otherId, other, asMember).body().path("data").size()).isZero();
        JsonNode received = asUser("GET", requests + "?direction=RECEIVED", null, otherId, other, asMember).body().path("data");
        assertThat(received.get(0).path("mode").asString()).isEqualTo("DATING");
        assertThat(asUser("POST", requests + "/" + received.get(0).path("requestId").asLong() + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        JsonNode dating = asUser("GET", "/v1/chat-rooms", null, meId, me, asMember).body().path("data");
        JsonNode friend = asUser("GET", "/v1/chat-rooms?mode=FRIEND", null, meId, me, asMember).body().path("data");
        assertThat(List.of(dating.size(), friend.size())).containsExactly(1, 1);
        assertThat(dating.get(0).path("roomId").asLong()).isNotEqualTo(friend.get(0).path("roomId").asLong());

        // 알림: 모드를 넣으면 그 모드와 계정 알림만. 읽음도 같다
        jdbc.update("insert into tb_user_notification (user_id, type_code, notified_at) values (?, 'SANCTIONED', ?)", otherId, now);
        assertThat(asUser("GET", "/v1/notifications", null, otherId, other, asMember).body().path("data").path("unreadCount").asLong()).isEqualTo(2);
        JsonNode friendNotices = asUser("GET", "/v1/notifications?mode=FRIEND", null, otherId, other, asMember).body().path("data");
        assertThat(friendNotices.path("unreadCount").asLong()).isEqualTo(1);
        assertThat(friendNotices.path("notifications").get(0).path("mode").isNull()).isTrue();
        assertThat(asUser("POST", "/v1/notifications/read", Map.of("notificationId", Long.MAX_VALUE, "mode", "FRIEND"), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/notifications?mode=DATING", null, otherId, other, asMember).body().path("data").path("unreadCount").asLong())
                .as("소개팅/맞선 알림은 안 읽은 채로 남는다").isEqualTo(1);

        // 소개팅/맞선 친구만 삭제하면 친구찾기 채팅방에서는 계속 보낼 수 있다
        assertThat(asUser("DELETE", "/v1/friends/" + other, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(friendUuids(meId, me)).isEmpty();
        assertThat(asUser("POST", "/v1/chat-rooms/" + dating.get(0).path("roomId").asLong() + "/messages", Map.of("content", "글"), meId, me, asMember).code()).isEqualTo("AUTH-409-17");
        assertThat(asUser("POST", "/v1/chat-rooms/" + friend.get(0).path("roomId").asLong() + "/messages", Map.of("content", "글"), meId, me, asMember).status()).isEqualTo(200);

        // 차단하면 두 모드 모두 끝난다
        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", me), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(count("select count(*) from tb_friend_request where requester_user_id = ? and status_code = 'ENDED'", meId)).isEqualTo(2);
        assertThat(count("select count(*) from tb_chat_room where user1_id = ? and closed_at is not null", Math.min(meId, otherId))).isEqualTo(2);
    }

    @Test
    @DisplayName("채팅: 친구가 되면 방이 생기고, 암호화해서 저장하며, 새 대화·안 읽은 수·읽음이 맞고, 친구를 삭제하면 보기만, 다시 친구가 되면 이어서 쓰고, 차단하면 양쪽에서 사라진다")
    void chat() throws Exception {
        Long meId = signupForMatch("chat-me", "01011110801", "F");
        Long otherId = signupForMatch("chat-other", "01011110802", "M");
        Long strangerId = signupForMatch("chat-stranger", "01011110803", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String api = "/v1/chat-rooms";
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").size()).isZero();
        introduce(meId, otherId);
        long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", other), meId, me, asMember).body().path("data").path("requestId").asLong();
        assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);

        JsonNode rooms = asUser("GET", api, null, meId, me, asMember).body().path("data");
        assertThat(rooms.size()).as("목록: %s", rooms).isEqualTo(1);
        assertThat(rooms.get(0).path("member").path("userUuid").asString()).isEqualTo(other);
        assertThat(rooms.get(0).path("lastMessage").isNull()).isTrue();
        long roomId = rooms.get(0).path("roomId").asLong();
        String messages = api + "/" + roomId + "/messages";

        // 가장 긴 글(한글 1,000자)도 저장되고, 특수문자는 그대로 돌아온다
        assertThat(asUser("POST", messages, Map.of("content", "가".repeat(1001)), meId, me, asMember).status()).isEqualTo(400);
        assertThat(asUser("POST", messages, Map.of("content", " "), meId, me, asMember).status()).isEqualTo(400);
        assertThat(asUser("POST", messages, Map.of("content", "가".repeat(1000)), meId, me, asMember).status()).isEqualTo(200);
        Result sent = asUser("POST", messages, Map.of("content", "커피 & <b>케이크</b>"), meId, me, asMember);
        assertThat(sent.body().path("data").path("content").asString()).isEqualTo("커피 & <b>케이크</b>");
        assertThat(jdbc.queryForList("select content from tb_chat_message where chat_room_id = ?", String.class, roomId))
                .hasSize(2).noneMatch(content -> content.contains("커피") || content.contains("가가"));

        // 동시에 보내도 모두 저장되고, 마지막 대화가 가장 큰 번호다
        assertThat(together(List.of(
                () -> asUser("POST", messages, Map.of("content", "하나"), meId, me, asMember),
                () -> asUser("POST", messages, Map.of("content", "둘"), otherId, other, asMember),
                () -> asUser("POST", messages, Map.of("content", "셋"), meId, me, asMember)))).containsOnly(200);
        long last = jdbc.queryForObject("select max(chat_message_id) from tb_chat_message where chat_room_id = ?", Long.class, roomId);
        assertThat(jdbc.queryForObject("select last_message_id from tb_chat_room where chat_room_id = ?", Long.class, roomId)).isEqualTo(last);

        JsonNode page = asUser("GET", messages + "?size=2", null, otherId, other, asMember).body().path("data");
        assertThat(page.path("messages").size()).isEqualTo(2);
        assertThat(page.path("hasMore").asBoolean()).isTrue();
        assertThat(page.path("messages").get(1).path("messageId").asLong()).isEqualTo(last);
        long oldest = page.path("messages").get(0).path("messageId").asLong();
        assertThat(asUser("GET", messages + "?before=" + oldest, null, otherId, other, asMember).body().path("data").path("messages").size()).isEqualTo(3);
        assertThat(asUser("GET", messages + "?after=0", null, otherId, other, asMember).body().path("data").path("messages").size()).isEqualTo(5);
        assertThat(asUser("GET", messages + "?after=" + last, null, otherId, other, asMember).body().path("data").path("messages").size()).isZero();
        assertThat(asUser("GET", messages + "?size=101", null, otherId, other, asMember).status()).isEqualTo(400);

        // 안 읽은 수는 상대가 보낸 것만 센다
        assertThat(asUser("GET", api, null, otherId, other, asMember).body().path("data").get(0).path("unreadCount").asLong()).isEqualTo(4);
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").get(0).path("unreadCount").asLong()).isEqualTo(1);
        assertThat(asUser("POST", api + "/" + roomId + "/read", Map.of("messageId", last), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", api, null, otherId, other, asMember).body().path("data").get(0).path("unreadCount").asLong()).isZero();
        assertThat(asUser("GET", messages, null, meId, me, asMember).body().path("data").path("partnerReadMessageId").asLong()).isEqualTo(last);

        assertThat(asUser("GET", messages, null, strangerId, uuidOf(strangerId), asMember).code()).as("남의 채팅방").isEqualTo("AUTH-404-07");
        assertThat(asUser("GET", api, null, meId, me, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING")).status()).as("승인 대기 회원").isEqualTo(403);

        // 친구를 삭제하면 볼 수만 있다
        assertThat(asUser("DELETE", "/v1/friends/" + other, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("POST", messages, Map.of("content", "글"), otherId, other, asMember).code()).isEqualTo("AUTH-409-17");
        JsonNode ended = asUser("GET", messages, null, otherId, other, asMember).body().path("data");
        assertThat(ended.path("messages").size()).isEqualTo(5);
        assertThat(ended.path("sendable").asBoolean()).isFalse();

        // 다시 요청하는 것도 동시에 눌러 한 번뿐이고, 다시 친구가 되면 예전 채팅방과 대화를 이어서 쓴다. 소개 기록이 없어도 된다
        jdbc.update("delete from tb_user_recommendation where user_id in (?, ?)", meId, otherId);
        String requests = "/v1/friend-requests";
        assertThat(together(List.of(
                () -> asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember)))).containsExactlyInAnyOrder(200, 409);
        assertThat(asUser("POST", messages, Map.of("content", "글"), meId, me, asMember).code()).as("수락 전").isEqualTo("AUTH-409-17");
        assertThat(asUser("POST", requests + "/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").get(0).path("roomId").asLong()).isEqualTo(roomId);
        assertThat(asUser("POST", messages, Map.of("content", "다시"), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", messages, null, meId, me, asMember).body().path("data").path("messages").size()).isEqualTo(6);

        // 전에 요청을 받았던 회원도 삭제한 뒤 먼저 요청할 수 있고, 서로 동시에 보내면 친구가 된다
        assertThat(asUser("DELETE", "/v1/friends/" + me, null, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(together(List.of(
                () -> asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", requests, Map.of("userUuid", me), otherId, other, asMember)))).containsOnly(200);
        assertThat(friendUuids(meId, me)).containsExactly(other);
        assertThat(count("select count(*) from tb_chat_room where user1_id = ?", Math.min(meId, otherId))).isEqualTo(1);

        // 차단하면 양쪽에서 사라지고, 풀어도 돌아오지 않는다
        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", me), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("DELETE", "/v1/blocks/" + me, null, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").size()).isZero();
        assertThat(asUser("GET", api, null, otherId, other, asMember).body().path("data").size()).isZero();
        assertThat(asUser("GET", messages, null, meId, me, asMember).code()).isEqualTo("AUTH-404-07");
    }

    /** 채팅 신호를 연결한다. 받은 신호와 끊긴 값(close 4001)이 events 에 쌓인다 */
    private java.net.http.WebSocket connectChat(Long userId, String deviceId, Map<String, String> headers, BlockingQueue<String> events) {
        try {
            java.net.http.WebSocket.Builder builder = HttpClient.newHttpClient().newWebSocketBuilder()
                    .header("X-Gateway-Secret", GATEWAY_SECRET).header("X-User-Id", userId.toString()).header("X-User-Uuid", uuidOf(userId));
            if (deviceId != null) {
                builder.header("X-Device-Id", deviceId);
            }
            headers.forEach(builder::header);
            return builder.buildAsync(URI.create("ws://127.0.0.1:" + port + "/v1/chat-socket"), new java.net.http.WebSocket.Listener() {
                @Override
                public java.util.concurrent.CompletionStage<?> onText(java.net.http.WebSocket socket, CharSequence data, boolean last) {
                    events.add(data.toString());
                    socket.request(1);
                    return null;
                }

                @Override
                public java.util.concurrent.CompletionStage<?> onClose(java.net.http.WebSocket socket, int statusCode, String reason) {
                    events.add("close " + statusCode);
                    return null;
                }
            }).join();
        } catch (java.util.concurrent.CompletionException e) {
            events.add("status " + ((java.net.http.WebSocketHandshakeException) e.getCause()).getResponse().statusCode());
            return null;
        }
    }

    @Test
    @DisplayName("채팅 신호: 저장된 뒤 두 회원에게만 오고, 거절된 글은 알리지 않으며, 승인 대기 회원은 연결할 수 없고, 로그아웃하면 끊긴다")
    void chatSocket() throws Exception {
        Long meId = signupForMatch("socket-me", "01011110981", "F");
        Long otherId = signupForMatch("socket-other", "01011110982", "M");
        Long strangerId = signupForMatch("socket-stranger", "01011110983", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        introduce(meId, otherId);
        long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", other), meId, me, asMember).body().path("data").path("requestId").asLong();
        assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        long roomId = asUser("GET", "/v1/chat-rooms", null, meId, me, asMember).body().path("data").get(0).path("roomId").asLong();
        String room = "/v1/chat-rooms/" + roomId;
        var tokenService = beanFactory.getBean(com.nova.anonymousplanet.auth.service.TokenService.class);
        for (Long id : List.of(meId, otherId, strangerId)) {
            tokenService.Issue(new com.nova.anonymousplanet.auth.dto.v1.TokenDto.IssueRequest(id, uuidOf(id), "socket-phone",
                    com.nova.anonymousplanet.core.constant.UserRoleCode.USER, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL));
        }

        BlockingQueue<String> rejected = new LinkedBlockingQueue<>();
        connectChat(meId, null, asMember, rejected);
        connectChat(meId, "socket-phone", Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING"), rejected);
        connectChat(meId, "socket-phone", Map.of("X-User-Role", "ROLE_MANAGER"), rejected);
        assertThat(rejected).containsExactly("status 401", "status 403", "status 403");

        BlockingQueue<String> mine = new LinkedBlockingQueue<>();
        BlockingQueue<String> others = new LinkedBlockingQueue<>();
        BlockingQueue<String> strangers = new LinkedBlockingQueue<>();
        connectChat(meId, "socket-phone", asMember, mine);
        connectChat(otherId, "socket-phone", asMember, others);
        connectChat(strangerId, "socket-phone", asMember, strangers);

        String signal = "{\"type\":\"%s\",\"roomId\":" + roomId + "}";
        assertThat(asUser("POST", room + "/messages", Map.of("content", " "), meId, me, asMember).status()).isEqualTo(400);
        Result sent = asUser("POST", room + "/messages", Map.of("content", "커피"), meId, me, asMember);
        assertThat(others.poll(5, TimeUnit.SECONDS)).isEqualTo(signal.formatted("NEW_MESSAGE"));
        assertThat(mine.poll(5, TimeUnit.SECONDS)).isEqualTo(signal.formatted("NEW_MESSAGE"));
        Map<String, Object> read = Map.of("messageId", sent.body().path("data").path("messageId").asLong());
        assertThat(asUser("POST", room + "/read", read, otherId, other, asMember).status()).isEqualTo(200);
        assertThat(mine.poll(5, TimeUnit.SECONDS)).isEqualTo(signal.formatted("READ"));
        assertThat(others.poll(5, TimeUnit.SECONDS)).isEqualTo(signal.formatted("READ"));
        assertThat(asUser("POST", room + "/read", read, otherId, other, asMember).status()).isEqualTo(200);

        // 같은 기기가 다시 연결하면 예전 연결만 끊긴다
        BlockingQueue<String> renewed = new LinkedBlockingQueue<>();
        connectChat(meId, "socket-phone", asMember, renewed);
        assertThat(mine.poll(5, TimeUnit.SECONDS)).as("다시 읽어도 신호는 없다").isEqualTo("close 4002");

        // 로그아웃하면 확인할 때 끊기고, 다른 회원은 그대로다
        var handler = beanFactory.getBean(com.nova.anonymousplanet.auth.member.socket.ChatSocketHandler.class);
        tokenService.logoutAll(me);
        handler.checkConnections();
        assertThat(renewed.poll(5, TimeUnit.SECONDS)).isEqualTo("close 4001");
        Thread.sleep(300); // 답(pong)이 돌아올 시간
        handler.checkConnections();
        assertThat(asUser("POST", room + "/messages", Map.of("content", "아직 연결됨"), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(others.poll(5, TimeUnit.SECONDS)).isEqualTo(signal.formatted("NEW_MESSAGE"));
        assertThat(strangers).as("남의 채팅방 신호는 오지 않는다").isEmpty();
    }

    @Test
    @DisplayName("알림함: 요청·수락·승인·반려·제재가 쌓이고, 읽음과 이어 보기가 맞으며, 취소·차단하면 사라지고, 오래된 것은 지워진다")
    void notifications() throws Exception {
        Long meId = signupForMatch("notice-me", "01011110911", "F");
        Long otherId = signupForMatch("notice-other", "01011110912", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        introduce(meId, otherId);
        assertThat(notificationsOf(meId, "").path("unreadCount").asLong()).isZero();

        long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", other), meId, me, asMember).body().path("data").path("requestId").asLong();
        JsonNode received = notificationsOf(otherId, "");
        assertThat(received.path("unreadCount").asLong()).as("알림: %s", received).isEqualTo(1);
        JsonNode first = received.path("notifications").get(0);
        assertThat(first.path("type").asString()).isEqualTo("FRIEND_REQUEST_RECEIVED");
        assertThat(first.path("referenceId").asLong()).isEqualTo(requestId);
        assertThat(first.path("member").path("userUuid").asString()).isEqualTo(me);
        assertThat(received.toString()).as("실명은 없다").doesNotContain("홍길동");

        // 보낸 회원이 정지되면 목록과 안 읽은 수에서 빠졌다가 풀리면 돌아온다
        updateAccount("update tb_user set status_code = 'SUSPENDED' where user_id = ?", meId);
        assertThat(notificationsOf(otherId, "").path("unreadCount").asLong()).isZero();
        assertThat(notificationsOf(otherId, "").path("notifications").size()).isZero();
        updateAccount("update tb_user set status_code = 'NORMAL' where user_id = ?", meId);

        assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        JsonNode accepted = notificationsOf(meId, "").path("notifications").get(0);
        assertThat(accepted.path("type").asString()).isEqualTo("FRIEND_ACCEPTED");
        assertThat(accepted.path("referenceId").asLong()).isEqualTo(jdbc.queryForObject(
                "select chat_room_id from tb_chat_room where user1_id = ? and user2_id = ?", Long.class, Math.min(meId, otherId), Math.max(meId, otherId)));

        // 승인 대기 회원도 반려·승인 결과를 본다
        updateAccount("update tb_user set status_code = 'PENDING' where user_id = ?", meId);
        assertThat(asAdmin("POST", "/v1/admin/members/" + me + "/reject", Map.of("reason", "사진")).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/notifications", null, meId, me, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING")).body()
                .path("data").path("notifications").get(0).path("type").asString()).isEqualTo("SIGNUP_REJECTED");
        assertThat(asAdmin("POST", "/v1/admin/members/" + me + "/approve", null).status()).isEqualTo(200);

        // 제재 알림은 제재를 취소하면 사라진다
        assertThat(report(me, otherId, other).status()).isEqualTo(200);
        long sanctionId = confirmThreat(me).path("sanctionId").asLong();
        JsonNode mine = notificationsOf(meId, "?size=2");
        assertThat(mine.path("notifications").get(0).path("type").asString()).isEqualTo("SANCTIONED");
        assertThat(mine.path("notifications").get(0).path("referenceId").asLong()).isEqualTo(sanctionId);
        assertThat(mine.path("notifications").get(1).path("type").asString()).isEqualTo("SIGNUP_APPROVED");
        assertThat(mine.path("unreadCount").asLong()).as("신고로 갈라선 상대의 수락 알림은 지워진다").isEqualTo(3);
        JsonNode next = notificationsOf(meId, "?before=" + mine.path("nextBefore").asLong());
        assertThat(next.path("notifications").size()).isEqualTo(1);
        assertThat(next.path("nextBefore").isNull()).isTrue();
        assertThat(asAdmin("POST", "/v1/admin/sanctions/" + sanctionId + "/cancel", Map.of("reason", "잘못 판단함")).status()).isEqualTo(200);
        assertThat(notificationsOf(meId, "").path("unreadCount").asLong()).isEqualTo(2);
        assertThat(notificationsOf(otherId, "").path("notifications").size()).as("신고한 회원의 알림도 지워진다").isZero();

        // 읽음은 그 번호까지만, 내 것만
        long rejectedId = next.path("notifications").get(0).path("notificationId").asLong();
        assertThat(asUser("POST", "/v1/notifications/read", Map.of(), meId, me, asMember).status()).isEqualTo(400);
        assertThat(asUser("POST", "/v1/notifications/read", Map.of("notificationId", Long.MAX_VALUE), otherId, other, asMember).status()).isEqualTo(200);
        assertThat(asUser("POST", "/v1/notifications/read", Map.of("notificationId", rejectedId), meId, me, asMember).status()).isEqualTo(200);
        JsonNode read = notificationsOf(meId, "");
        assertThat(read.path("unreadCount").asLong()).isEqualTo(1);
        assertThat(read.path("notifications").get(0).path("read").asBoolean()).isFalse();
        assertThat(read.path("notifications").get(1).path("read").asBoolean()).isTrue();
        assertThat(asUser("GET", "/v1/notifications?size=101", null, meId, me, asMember).status()).isEqualTo(400);

        jdbc.update("update tb_user_notification set notified_at = ? where notification_id = ?", java.time.LocalDateTime.now().minusDays(91), rejectedId);
        notificationService.deleteExpired();
        assertThat(notificationsOf(meId, "").path("notifications").size()).isEqualTo(1);
    }

    @Test
    @DisplayName("고객센터 문의: 암호화해 저장되고, 승인 대기 회원도 하며, 답변하면 알림이 오고 할 일이 줄고, 다른 회원은 볼 수 없으며, 하루 5개까지다")
    void inquiries() throws Exception {
        long before = todos().path("unansweredInquiries").asLong();
        Long meId = signupForMatch("inquiry-me", "01011110931", "F");
        Long otherId = signupForMatch("inquiry-other", "01011110932", "M");
        String me = uuidOf(meId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");

        Result created = inquire(meId, me, "제목 & 1", "PENDING");
        assertThat(created.status()).as("문의 응답: %s", created.body()).isEqualTo(200);
        long id = created.body().path("data").path("inquiryId").asLong();
        assertThat(jdbc.queryForObject("select title from tb_inquiry where inquiry_id = ?", String.class, id)).doesNotContain("제목");
        for (int i = 2; i <= 5; i++) {
            assertThat(inquire(meId, me, "제목 " + i, "NORMAL").status()).isEqualTo(200);
        }
        assertThat(inquire(meId, me, "제목 6", "NORMAL").code()).isEqualTo("AUTH-429-02");
        assertThat(todos().path("unansweredInquiries").asLong() - before).isEqualTo(5);

        JsonNode mine = asUser("GET", "/v1/inquiries?size=2", null, meId, me, asMember).body().path("data");
        assertThat(mine.path("totalElements").asLong()).isEqualTo(5);
        assertThat(mine.path("content").get(0).path("title").asString()).as("최근 순").isEqualTo("제목 5");
        JsonNode detail = asUser("GET", "/v1/inquiries/" + id, null, meId, me, asMember).body().path("data");
        assertThat(detail.path("summary").path("title").asString()).isEqualTo("제목 & 1");
        assertThat(detail.path("content").asString()).as("원래 글자 그대로").isEqualTo("내용 <b>\n둘째 줄");
        assertThat(detail.path("answer").isNull()).isTrue();
        String fileUrl = detail.path("files").get(0).path("url").asString().replace("/api/auth", "");
        assertThat(inquiryFileStatus(fileUrl, meId, me, "ROLE_USER")).isEqualTo(200);
        assertThat(inquiryFileStatus(fileUrl, otherId, uuidOf(otherId), "ROLE_USER")).as("다른 회원의 파일").isEqualTo(404);
        assertThat(asUser("GET", "/v1/inquiries/" + id, null, otherId, uuidOf(otherId), asMember).code()).isEqualTo("AUTH-404-09");
        assertThat(asUser("GET", "/v1/admin/inquiries", null, meId, me, asMember).status()).isEqualTo(403);
        assertThat(asAnalyst("/v1/admin/inquiries").status()).isEqualTo(403);

        String today = java.time.LocalDate.now().toString();
        String list = "/v1/admin/inquiries?category=ERROR&size=100&from=" + today + "&to=" + today;
        assertThat(inquiryIds(list + "&status=RECEIVED")).as("오래 기다린 순서").containsSubsequence(id, id + 1);
        assertThat(inquiryIds(list + "&status=ANSWERED")).doesNotContain(id);
        assertThat(inquiryIds("/v1/admin/inquiries?size=100&to=2000-01-01")).isEmpty();
        String path = "/v1/admin/inquiries/" + id;
        JsonNode adminDetail = asManager("GET", path, null).body().path("data");
        assertThat(adminDetail.path("member").path("userUuid").asString()).isEqualTo(me);
        assertThat(inquiryFileStatus(adminDetail.path("inquiry").path("files").get(0).path("url").asString().replace("/api/auth", ""), 9_001L, "test-manager", "ROLE_MANAGER")).isEqualTo(200);

        Result answered = asManager("POST", path + "/answer", Map.of("answer", "답변 <확인>"));
        assertThat(answered.status()).as("답변 응답: %s", answered.body()).isEqualTo(200);
        assertThat(asManager("POST", path + "/answer", Map.of("answer", "또")).code()).isEqualTo("AUTH-409-18");
        assertThat(inquiryIds(list)).as("답변한 것은 뒤로 간다").containsSubsequence(id + 1, id);
        assertThat(asUser("GET", "/v1/inquiries/" + id, null, meId, me, asMember).body().path("data").path("answer").asString()).isEqualTo("답변 <확인>");
        JsonNode notice = asUser("GET", "/v1/notifications", null, meId, me, asMember).body().path("data").path("notifications").get(0);
        assertThat(notice.path("type").asString()).isEqualTo("INQUIRY_ANSWERED");
        assertThat(notice.path("referenceId").asLong()).isEqualTo(id);
        assertThat(todos().path("unansweredInquiries").asLong() - before).isEqualTo(4);

        // 탈퇴하고 보관 기간이 지나면 문의와 첨부 파일도 지워진다
        String key = jdbc.queryForObject("select storage_key from tb_inquiry_file where inquiry_id = ?", String.class, id);
        assertThat(fileStorage.load(key)).isPresent();
        assertThat(asUser("POST", "/v1/members/me/withdraw", Map.of("password", PASSWORD), meId, me, asMember).status()).isEqualTo(200);
        updateAccount("update tb_user set withdrawn_at = ? where user_id = ?", java.time.LocalDateTime.now().minusMonths(7), meId);
        withdrawnMemberCleaner.purgeExpired();
        assertThat(count("select count(*) from tb_inquiry where user_id = ?", meId)).isZero();
        assertThat(count("select count(*) from tb_inquiry_file where inquiry_id between ? and ?", id, id + 4)).isZero();
        assertThat(fileStorage.load(key)).isEmpty();
        assertThat(todos().path("unansweredInquiries").asLong()).isEqualTo(before);
    }

    @Autowired
    com.nova.anonymousplanet.auth.member.service.GuestInquiryCleaner guestInquiryCleaner;

    @Test
    @DisplayName("비회원 문의: 로그인 없이 문의하고 번호와 비밀번호로 답변을 보며, 암호화해 저장하고, 여러 번 틀리면 막히고, IP마다 하루 5건, 1년 뒤 지운다")
    void guestInquiries() throws Exception {
        long before = todos().path("unansweredGuestInquiries").asLong();
        Map<String, String> ip = Map.of("X-Client-IP", "203.0.113.7");
        Map<String, Object> body = Map.of("category", "PARTNERSHIP", "name", "김손님", "email", "guest-flow@example.com",
                "title", "제목 & 1", "content", "내용 <b>\n둘째 줄", "password", "pass12", "privacyAgreedYn", "Y");

        Result created = post("/v1/guest-inquiries", body, ip);
        assertThat(created.status()).as("문의 응답: %s", created.body()).isEqualTo(200);
        String no = created.body().path("data").path("inquiryNo").asString();
        Map<String, Object> row = jdbc.queryForMap("select * from tb_guest_inquiry where inquiry_no = ?", no);
        assertThat(row.values().stream().map(String::valueOf)).as("암호화와 해시")
                .noneMatch(value -> value.contains("김손님") || value.contains("guest-flow") || value.contains("제목") || value.contains("둘째") || value.contains("pass12"));
        long id = ((Number) row.get("inquiry_id")).longValue();

        // 같은 IP는 동시에 보내도 하루 5건까지, 다른 IP는 된다
        assertThat(together(java.util.Collections.nCopies(6, () -> post("/v1/guest-inquiries", body, ip)))).containsExactlyInAnyOrder(200, 200, 200, 200, 429, 429);
        assertThat(post("/v1/guest-inquiries", body, ip).code()).isEqualTo("AUTH-429-02");
        String otherNo = post("/v1/guest-inquiries", body, Map.of("X-Client-IP", "203.0.113.8")).body().path("data").path("inquiryNo").asString();
        assertThat(todos().path("unansweredGuestInquiries").asLong() - before).isEqualTo(6);

        // 답변 확인
        Map<String, String> right = Map.of("inquiryNo", no.toLowerCase().replace("-", ""), "password", "pass12");
        JsonNode mine = post("/v1/guest-inquiries/lookup", right, Map.of()).body().path("data");
        assertThat(mine.path("title").asString()).as("원래 글자 그대로").isEqualTo("제목 & 1");
        assertThat(mine.path("content").asString()).isEqualTo("내용 <b>\n둘째 줄");
        assertThat(mine.path("status").asString()).isEqualTo("RECEIVED");
        assertThat(mine.toString()).as("이름과 이메일은 돌려주지 않는다").doesNotContain("김손님", "guest-flow");

        // 관리자
        Long memberId = signupForMatch("guest-inquiry-member", "01011110971", "F");
        String admin = "/v1/admin/guest-inquiries";
        assertThat(asUser("GET", admin, null, memberId, uuidOf(memberId), Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(403);
        assertThat(asAnalyst(admin).status()).isEqualTo(403);
        String today = java.time.LocalDate.now().toString();
        String list = admin + "?category=PARTNERSHIP&size=100&from=" + today + "&to=" + today;
        JsonNode waiting = asManager("GET", list + "&status=RECEIVED", null).body().path("data");
        assertThat(waiting.path("totalElements").asLong()).isEqualTo(6);
        assertThat(waiting.path("content").get(0).path("inquiryId").asLong()).as("오래 기다린 것 먼저").isEqualTo(id);
        assertThat(waiting.path("content").get(0).path("name").asString()).isEqualTo("김손님");
        assertThat(waiting.toString()).as("이메일은 상세에만").doesNotContain("guest-flow");
        assertThat(asManager("GET", admin + "/" + id, null).body().path("data").path("email").asString()).isEqualTo("guest-flow@example.com");
        assertThat(together(List.of(
                () -> asManager("POST", admin + "/" + id + "/answer", Map.of("answer", "답변 <확인>")),
                () -> asManager("POST", admin + "/" + id + "/answer", Map.of("answer", "답변 <확인>"))))).as("동시에 답하면 하나만").containsExactlyInAnyOrder(200, 409);
        assertThat(asManager("GET", list, null).body().path("data").path("content").get(5).path("inquiryId").asLong()).as("답변한 것은 뒤로").isEqualTo(id);
        assertThat(todos().path("unansweredGuestInquiries").asLong() - before).isEqualTo(5);
        assertThat(post("/v1/guest-inquiries/lookup", right, Map.of()).body().path("data").path("answer").asString()).isEqualTo("답변 <확인>");

        // 틀리면 404, 5번 틀린 뒤에는 맞는 비밀번호도 429. 다른 문의에는 영향이 없다
        assertThat(post("/v1/guest-inquiries/lookup", Map.of("inquiryNo", "2222-2222-2222", "password", "pass12"), Map.of()).code()).isEqualTo("AUTH-404-11");
        for (int i = 0; i < 5; i++) {
            assertThat(post("/v1/guest-inquiries/lookup", Map.of("inquiryNo", no, "password", "wrong1"), Map.of()).code()).isEqualTo("AUTH-404-11");
        }
        assertThat(post("/v1/guest-inquiries/lookup", right, Map.of()).code()).isEqualTo("AUTH-429-03");
        assertThat(post("/v1/guest-inquiries/lookup", Map.of("inquiryNo", otherNo, "password", "pass12"), Map.of()).status()).isEqualTo(200);

        // 답변하고 1년이 지난 것만 지운다. 답변하지 않은 것은 오래돼도 남는다
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        jdbc.update("update tb_guest_inquiry set inquired_at = ? where inquiry_no = ?", now.minusYears(3), otherNo);
        jdbc.update("update tb_guest_inquiry set answered_at = ? where inquiry_id = ?", now.minusYears(1).plusDays(1), id);
        guestInquiryCleaner.deleteExpired();
        assertThat(count("select count(*) from tb_guest_inquiry where inquiry_no in (?, ?)", no, otherNo)).isEqualTo(2);
        jdbc.update("update tb_guest_inquiry set answered_at = ? where inquiry_id = ?", now.minusYears(1).minusDays(1), id);
        guestInquiryCleaner.deleteExpired();
        assertThat(count("select count(*) from tb_guest_inquiry where inquiry_no in (?, ?)", no, otherNo)).isEqualTo(1);
        jdbc.update("delete from tb_guest_inquiry");
    }

    @Test
    @DisplayName("설문 문항: 숨긴 채 맨 뒤에 등록되고, 순서와 공개를 바꾸며, 가장 긴 글자도 저장되고, 매니저는 보기만 하고 분석가는 403")
    void surveyQuestions() throws Exception {
        String url = "/v1/admin/survey-questions";
        String max = "가".repeat(50);
        Map<String, Object> body = new HashMap<>(Map.of("category", "MONEY", "question", "돈 & <저축>?", "questionEn", "Money?", "questionJa", "가".repeat(200),
                "choices", List.of(Map.of("text", "집 & 땅", "textEn", "House"), Map.of("text", max, "textEn", max, "textJa", max, "textZh", max),
                        Map.of("text", "나".repeat(50), "textEn", "b", "textJa", max, "textZh", max), Map.of("text", "라", "textEn", "d", "textJa", max, "textZh", max))));

        Result created = asAdmin("POST", url, body);
        assertThat(created.status()).as("등록 응답: %s", created.body()).isEqualTo(200);
        long first = created.body().path("data").path("questionId").asLong();
        body.put("question", "둘째");
        JsonNode second = asAdmin("POST", url, body).body().path("data");
        assertThat(second.path("sortOrder").asInt() - created.body().path("data").path("sortOrder").asInt()).isEqualTo(10);
        assertThat(second.path("visible").asBoolean()).isFalse();

        JsonNode detail = asManager("GET", url + "/" + first, null).body().path("data");
        assertThat(detail.path("question").asString()).as("원래 글자 그대로").isEqualTo("돈 & <저축>?");
        assertThat(detail.path("choices").get(0).path("text").asString()).isEqualTo("집 & 땅");
        assertThat(detail.path("choices").get(1).path("textZh").asString()).isEqualTo(max);
        assertThat(asManager("POST", url, body).status()).isEqualTo(403);
        assertThat(asAnalyst(url).status()).isEqualTo(403);

        assertThat(asAdmin("PUT", url + "/" + second.path("questionId").asLong() + "/order", Map.of("sortOrder", 0)).status()).isEqualTo(200);
        assertThat(asAdmin("PUT", url + "/" + first + "/visibility", Map.of("visible", true)).status()).isEqualTo(200);
        JsonNode all = asManager("GET", url + "?category=MONEY&size=100", null).body().path("data").path("content");
        assertThat(all.get(0).path("questionId").asLong()).as("순서 0이 맨 앞").isEqualTo(second.path("questionId").asLong());
        JsonNode visible = asManager("GET", url + "?category=MONEY&visible=true", null).body().path("data");
        assertThat(visible.path("totalElements").asLong()).isEqualTo(1);
        assertThat(visible.path("content").get(0).path("questionId").asLong()).isEqualTo(first);
        body.put("question", "바꾼 질문");
        assertThat(asAdmin("PUT", url + "/" + first, body).body().path("data").path("question").asString()).isEqualTo("바꾼 질문");
        assertThat(asManager("GET", url + "/" + first, null).body().path("data").path("visible").asBoolean()).as("수정해도 공개는 그대로").isTrue();
        assertThat(asManager("GET", url + "/999999", null).code()).isEqualTo("AUTH-404-12");
        jdbc.update("delete from tb_survey_question");
    }

    @Test
    @DisplayName("맞선 설문: 공개한 문항을 순서대로 3개 묻고, 동시에 내도 한 번만 저장되며, 답변한 문항은 고칠 수 없고 다음 날 남은 문항을 묻는다")
    void survey() throws Exception {
        String url = "/v1/admin/survey-questions";
        List<Long> ids = new java.util.ArrayList<>();
        Map<String, Object> question = new HashMap<>(Map.of("category", "MONEY", "questionEn", "Q", "choices",
                List.of(Map.of("text", "집 & 땅", "textEn", "a"), Map.of("text", "산", "textEn", "b"))));
        for (int i = 1; i <= 5; i++) {
            question.put("question", "질문 " + i);
            ids.add(asAdmin("POST", url, question).body().path("data").path("questionId").asLong());
            if (i < 5) { // 마지막 문항은 숨긴 채로 둔다
                assertThat(asAdmin("PUT", url + "/" + ids.getLast() + "/visibility", Map.of("visible", true)).status()).isEqualTo(200);
            }
        }
        Long meId = signupForMatch("survey-me", "01011110972", "F");
        String me = uuidOf(meId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");

        JsonNode today = asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data");
        assertThat(today.path("submitted").asBoolean()).isFalse();
        assertThat(today.path("questions").size()).isEqualTo(3);
        assertThat(today.path("questions").get(0).path("questionId").asLong()).isEqualTo(ids.getFirst());
        assertThat(today.path("questions").get(0).path("choices").get(0).path("text").asString()).as("원래 글자 그대로").isEqualTo("집 & 땅");

        List<Map<String, Object>> answers = ids.subList(0, 3).stream().map(id -> Map.<String, Object>of("questionId", id, "choiceNo", 2)).toList();
        assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", answers.subList(0, 2)), meId, me, asMember).code()).isEqualTo("AUTH-409-23");
        List<Integer> statuses = together(java.util.Collections.nCopies(3,
                () -> asUser("POST", "/v1/surveys/today", Map.of("answers", answers), meId, me, asMember)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409);
        assertThat(count("select count(*) from tb_survey_answer where user_id = ?", meId)).isEqualTo(3);
        JsonNode submitted = asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data");
        assertThat(submitted.path("submitted").asBoolean()).isTrue();
        assertThat(submitted.path("questions").size()).isZero();

        question.put("question", "바꾼 질문");
        assertThat(asAdmin("PUT", url + "/" + ids.getFirst(), question).code()).isEqualTo("AUTH-409-22");
        assertThat(asAdmin("PUT", url + "/" + ids.get(3), question).status()).as("답변이 없는 문항은 고칠 수 있다").isEqualTo(200);
        JsonNode list = asManager("GET", url + "?category=MONEY&size=100", null).body().path("data").path("content");
        List<Long> answered = new java.util.ArrayList<>();
        list.forEach(row -> { if (row.path("answered").asBoolean()) { answered.add(row.path("questionId").asLong()); } });
        assertThat(answered).containsExactlyElementsOf(ids.subList(0, 3));

        JsonNode mine = asUser("GET", "/v1/surveys/answers?size=2", null, meId, me, asMember).body().path("data");
        assertThat(mine.path("totalElements").asInt()).isEqualTo(3);
        assertThat(mine.path("content").get(0).path("question").path("questionId").asLong()).as("최근에 답한 것부터").isEqualTo(ids.get(2));
        assertThat(mine.path("content").get(0).path("choiceNo").asInt()).isEqualTo(2);

        jdbc.update("update tb_survey_answer set survey_date = ? where user_id = ?", java.time.LocalDate.now().minusDays(30), meId);
        JsonNode nextDay = asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data").path("questions");
        assertThat(nextDay.size()).as("숨긴 문항은 묻지 않는다").isEqualTo(1);
        assertThat(nextDay.get(0).path("questionId").asLong()).isEqualTo(ids.get(3));

        // 답한 지 1년이 지나면 새 질문 뒤에 다시 묻고, 답하면 예전 답이 바뀐다
        jdbc.update("update tb_survey_answer set survey_date = ? where user_id = ? and question_id = ?",
                java.time.LocalDate.now().minusYears(2), meId, ids.getFirst());
        JsonNode again = asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data").path("questions");
        assertThat(again.size()).isEqualTo(2);
        assertThat(again.get(1).path("questionId").asLong()).isEqualTo(ids.getFirst());
        assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", List.of(Map.of("questionId", ids.get(3), "choiceNo", 1),
                Map.of("questionId", ids.getFirst(), "choiceNo", 2))), meId, me, asMember).status()).isEqualTo(200);
        assertThat(jdbc.queryForList("select choice_no from tb_survey_answer where user_id = ? and question_id = ?", Integer.class, meId, ids.getFirst()))
                .containsExactly(2);

        // 통계: 답변이 5개가 되기 전에는 보기별 수를 가린다. 분석가도 볼 수 있다
        JsonNode few = asAnalyst("/v1/admin/statistics/surveys").body().path("data").path("content").get(0);
        assertThat(few.path("answers").asLong()).isEqualTo(1);
        assertThat(few.path("hidden").asBoolean()).isTrue();
        assertThat(few.path("choices").get(1).path("count").isNull()).isTrue();
        for (int i = 1; i <= 4; i++) {
            jdbc.update("insert into tb_survey_answer (user_id, question_id, choice_no, survey_date) values (?, ?, 1, '2026-01-01')", -i, ids.getFirst());
        }
        JsonNode enough = asAnalyst("/v1/admin/statistics/surveys").body().path("data").path("content").get(0);
        assertThat(enough.path("choices").get(0).path("count").asLong()).isEqualTo(4);
        assertThat(enough.path("choices").get(0).path("rate").asDouble()).isEqualTo(80.0);
        assertThat(enough.path("choices").get(1).path("count").asLong()).isEqualTo(1);
        jdbc.update("delete from tb_survey_answer");
        jdbc.update("delete from tb_survey_question");
    }

    @Test
    @DisplayName("설문 매칭: 답이 비슷한 회원이 맨 먼저 소개되고, 점수가 남고, 비슷한 분류가 카드에 나온다")
    void surveyMatching() throws Exception {
        String url = "/v1/admin/survey-questions";
        Map<String, Object> question = Map.of("category", "MONEY", "question", "질문", "questionEn", "Q", "choices",
                List.of(Map.of("text", "가", "textEn", "a"), Map.of("text", "나", "textEn", "b"), Map.of("text", "다", "textEn", "c")));
        Long meId = signupForMatch("survey-match-me", "01011110973", "F");
        Long bestId = signupForMatch("survey-match-best", "01011110974", "M");
        for (int i = 0; i < 5; i++) {
            long id = asAdmin("POST", url, question).body().path("data").path("questionId").asLong();
            Result changed = asAdmin("PUT", url + "/" + id + "/matching", Map.of("importance", 3, "compare", "CLOSE"));
            assertThat(changed.body().path("data").path("importance").asInt()).as("응답: %s", changed.body()).isEqualTo(3);
            assertThat(changed.body().path("data").path("compare").asString()).isEqualTo("CLOSE");
            for (Long userId : List.of(meId, bestId)) {
                jdbc.update("insert into tb_survey_answer (user_id, question_id, choice_no, survey_date) values (?, ?, ?, '2026-01-01')",
                        userId, id, i == 0 && userId.equals(bestId) ? 2 : 1); // 한 문항만 한 칸 다르다
            }
        }
        jdbc.update("update tb_user_profile set birthDate = '1985-05-05' where user_id = ?", meId); // 프로필 점수가 모두 100점이면 순서를 알 수 없다
        Result today = asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), Map.of("X-User-Role", "ROLE_USER"));
        assertThat(today.status()).as("소개 응답: %s", today.body()).isEqualTo(200);
        JsonNode first = today.body().path("data").get(0);
        assertThat(first.path("userUuid").asString()).isEqualTo(uuidOf(bestId));
        assertThat(first.path("similarCategories").toString()).isEqualTo("[\"MONEY\"]");
        assertThat(jdbc.queryForMap("select survey_score, survey_count from tb_user_recommendation where user_id = ? and target_user_id = ?", meId, bestId).values())
                .extracting(value -> ((Number) value).intValue()).containsExactly(90, 5);

        // 점수 비율을 바꾸면 다음 소개부터 새 비율로 계산하고, 통계에서 비율별로 나눠 본다
        String weights = "/v1/admin/matching-weights";
        long before = asManager("GET", weights, null).body().path("data").path("weightId").asLong();
        Map<String, Object> changed = Map.of("hobby", 10, "age", 0, "region", 90, "lifestyle", 0);
        assertThat(asManager("PUT", weights, changed).status()).isEqualTo(403);
        assertThat(asAdmin("PUT", weights, Map.of("hobby", 10, "age", 0, "region", 80, "lifestyle", 0)).code()).isEqualTo("AUTH-400-23");
        long after = asAdmin("PUT", weights, changed).body().path("data").path("weightId").asLong();
        assertThat(after).isGreaterThan(before);
        assertThat(count("select count(*) from tb_user_recommendation where user_id = ? and weight_id = ?", meId, before)).isPositive();
        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(200);
        assertThat(count("select count(*) from tb_user_recommendation where user_id = ? and weight_id = ? and age_score = 0 and region_score = 90", meId, after))
                .isPositive();
        JsonNode byWeight = asAnalyst("/v1/admin/statistics/matching/weights").body().path("data").get(0);
        assertThat(byWeight.path("weight").path("region").asInt()).isEqualTo(90);
        assertThat(byWeight.path("recommendations").asLong()).isPositive();
        jdbc.update("update tb_user_recommendation set weight_id = ?", before);
        jdbc.update("delete from tb_matching_weight where weight_id = ?", after);
        jdbc.update("delete from tb_survey_answer");
        jdbc.update("delete from tb_survey_question");
    }

    /** 문의 첨부 파일은 올린 형식(PNG) 그대로 받는다 */
    private int inquiryFileStatus(String path, Long userId, String userUuid, String role) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .header("X-User-Role", role)
                .header("X-User-Status", "NORMAL")
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 200) {
                assertThat(response.headers().firstValue("Content-Type")).contains("image/png");
                assertThat(response.body()).isEqualTo(TestImages.png(20, 10));
            }
            return response.statusCode();
        }
    }

    private List<Long> inquiryIds(String path) throws Exception {
        Result result = asManager("GET", path, null);
        assertThat(result.status()).as("문의 목록 응답: %s", result.body()).isEqualTo(200);
        List<Long> ids = new java.util.ArrayList<>();
        result.body().path("data").path("content").forEach(row -> ids.add(row.path("inquiry").path("inquiryId").asLong()));
        return ids;
    }

    /** 이미지 하나를 붙여 문의한다 */
    private Result inquire(Long userId, String userUuid, String title, String userStatus) throws Exception {
        String boundary = "nova-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        for (var field : Map.of("category", "ERROR", "title", title, "content", "내용 <b>\n둘째 줄").entrySet()) {
            body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey() + "\"\r\n\r\n"
                    + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"files\"; filename=\"화면.png\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(TestImages.png(20, 10));
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/v1/inquiries"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString())
                .header("X-User-Uuid", userUuid)
                .header("X-User-Role", "ROLE_USER")
                .header("X-User-Status", userStatus)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
    }

    @Test
    @DisplayName("탈퇴 회원 개인정보: 6개월이 지나면 이름·프로필·사진·채팅·알림이 지워지고, 신고 증거는 남으며, 제재가 끝나야 재가입 제한 값도 지워진다")
    void purgeWithdrawnMember() throws Exception {
        Long meId = signupForMatch("purge-me", "01011110921", "F");
        Long friendId = signupForMatch("purge-friend", "01011110922", "M");
        Long reporterId = signupForMatch("purge-reporter", "01011110923", "M");
        String me = uuidOf(meId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        assertThat(asUser("PUT", "/v1/members/me/preference", Map.of("minAge", 20, "maxAge", 60), meId, me, asMember).status()).isEqualTo(200);
        String imageKey = me + "/" + java.util.UUID.randomUUID() + ".jpg";
        fileStorage.save(imageKey, new byte[]{1});
        jdbc.update("insert into tb_profile_image (user_id, imageUrl, isMain, id_photo_yn, sortOrder) values (?, ?, 'Y', 'N', 1)", meId, imageKey);
        List<String> chatImages = new java.util.ArrayList<>();
        for (Long partnerId : List.of(friendId, reporterId)) {
            introduce(meId, partnerId);
            long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", uuidOf(partnerId)), meId, me, asMember).body().path("data").path("requestId").asLong();
            assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, partnerId, uuidOf(partnerId), asMember).status()).isEqualTo(200);
            Long roomId = jdbc.queryForObject("select max(chat_room_id) from tb_chat_room", Long.class);
            assertThat(asUser("POST", "/v1/chat-rooms/" + roomId + "/messages", Map.of("content", "안녕"), meId, me, asMember).status()).isEqualTo(200);
            assertThat(sendImage("/v1/chat-rooms/" + roomId, TestImages.png(20, 10), meId, me).status()).isEqualTo(200);
            chatImages.add(jdbc.queryForObject("select image_key from tb_chat_message where chat_room_id = ? and image_key is not null", String.class, roomId));
        }
        assertThat(report(me, reporterId, uuidOf(reporterId)).status()).isEqualTo(200);
        long sanctionId = confirmThreat(me).path("sanctionId").asLong();
        long reportId = jdbc.queryForObject("select report_id from tb_user_sanction where sanction_id = ?", Long.class, sanctionId);
        assertThat(asUser("POST", "/v1/members/me/withdraw", Map.of("password", PASSWORD), meId, me, asMember).status()).isEqualTo(200);

        String memos = "/v1/admin/members/" + me + "/memos";
        assertThat(asManager("POST", memos, Map.of("content", "환불 문의 전화")).status()).as("탈퇴한 회원에게도 메모를 쓸 수 있다").isEqualTo(200);

        jdbc.update("insert into tb_survey_answer (user_id, question_id, choice_no, survey_date) values (?, 1, 1, '2026-01-01')", meId);
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        updateAccount("update tb_user set withdrawn_at = ? where user_id = ?", now.minusMonths(6).plusDays(1), meId);
        withdrawnMemberCleaner.purgeExpired();
        assertThat(count("select count(*) from tb_user_privacy where user_id = ?", meId)).as("6개월 전에는 그대로").isEqualTo(1);
        String withdrawnList = "/v1/admin/members?status=WITHDRAWN&size=100";
        jdbc.update("update tb_user_profile set dating_enabled_yn = 'N' where user_id = ?", meId); // 맞선 회원은 매니저 목록에 나오지 않아 일반회원으로 본다
        JsonNode beforePurge = asManager("GET", withdrawnList, null).body().path("data");
        assertThat(beforePurge.path("content").toString()).as("지우기 전에는 매니저에게도 보인다").contains(me);
        int managerBefore = beforePurge.path("totalElements").asInt();
        // 다른 테스트가 이미 지운 회원은 관리자에게만 보이므로 따로 센다
        int adminBefore = asAdmin("GET", withdrawnList, null).body().path("data").path("totalElements").asInt();

        updateAccount("update tb_user set withdrawn_at = ? where user_id = ?", now.minusMonths(6).minusDays(1), meId);
        withdrawnMemberCleaner.purgeExpired();
        for (String table : List.of("tb_user_privacy", "tb_profile_image", "tb_user_hobby", "tb_user_introduction", "tb_user_ideal", "tb_user_notification", "tb_member_memo", "tb_survey_answer")) {
            assertThat(count("select count(*) from " + table + " where user_id = ?", meId)).as(table).isZero();
        }
        assertThat(count("select count(*) from tb_user_notification where actor_user_id = ?", meId)).isZero();
        assertThat(count("select count(*) from tb_chat_room where user1_id = ? or user2_id = ?", meId, meId)).isZero();
        assertThat(count("select count(*) from tb_chat_message where sender_user_id = ?", meId)).isZero();
        Map<String, Object> profile = jdbc.queryForMap("select nickname, birthDate, jobDetail, highSchool from tb_user_profile where user_id = ?", meId);
        assertThat(profile.values()).containsOnlyNulls();
        assertThat(fileStorage.load(imageKey)).as("프로필 사진 파일").isEmpty();
        assertThat(fileStorage.load(chatImages.get(0))).as("채팅 사진 파일").isEmpty();
        assertThat(fileStorage.load(chatImages.get(1))).as("신고 증거로 쓰는 채팅 사진은 남는다").isPresent();

        assertThat(asManager("POST", memos, Map.of("content", "지운 뒤 메모")).code()).isEqualTo("AUTH-409-20");

        // 회원 목록에서는 매니저에게만 빠지고, 전체 개수에서도 빠진다
        for (Result list : List.of(asAdmin("GET", withdrawnList, null), asSuper("GET", withdrawnList, null))) {
            assertThat(list.body().path("data").path("totalElements").asInt()).as("관리자 이상: %s", list.body()).isEqualTo(adminBefore);
            assertThat(list.body().path("data").path("content").toString()).contains(me);
        }
        JsonNode managerList = asManager("GET", withdrawnList, null).body().path("data");
        assertThat(managerList.path("totalElements").asInt()).as("매니저: %s", managerList).isEqualTo(managerBefore - 1);
        assertThat(managerList.path("content").toString()).doesNotContain(me);

        // 관리자 화면은 그대로 열리고, 신고된 대화도 볼 수 있다
        JsonNode detail = asAdmin("GET", "/v1/admin/members/" + me, null).body().path("data");
        assertThat(detail.path("purgedAt").asString()).as("상세: %s", detail).isNotEmpty();
        assertThat(detail.path("info").path("account").path("email").isNull()).isTrue();
        assertThat(asManager("GET", "/v1/admin/members/" + me, null).status()).isEqualTo(200);
        assertThat(asManager("GET", "/v1/admin/reports/" + reportId, null).status()).isEqualTo(200);
        assertThat(asManager("GET", "/v1/admin/reports/" + reportId + "/messages", null).body().path("data").size()).isEqualTo(2);
        assertThat(asUser("GET", "/v1/friends", null, friendId, uuidOf(friendId), asMember).body().path("data").size()).isZero();

        // 제재 점수가 유효한 동안은 재가입을 막을 값을 남기고, 2년이 지나면 지운다
        String hash = "select count(*) from tb_user where email_hash like 'released:%' and user_id = ?";
        assertThat(count(hash, meId)).isZero();
        jdbc.update("update tb_user_sanction set started_at = ? where sanction_id = ?", now.minusYears(2).minusDays(1), sanctionId);
        withdrawnMemberCleaner.purgeExpired();
        assertThat(count(hash, meId)).isEqualTo(1);
        assertThat(signup("purge-me@example.com", "01011110921", "ci-purge-me").status()).as("같은 정보로 새로 가입").isEqualTo(200);
    }

    @Test
    @DisplayName("회원 메모: 암호화해 저장하고, 관리자끼리만 보며, 쓴 사람과 최고관리자만 지우고, 동시에 써도 100개를 넘지 않는다")
    void memberMemos() throws Exception {
        Long memberId = signupForMatch("memo-member", "01011110961", "F");
        Long otherId = signupForMatch("memo-other", "01011110962", "M");
        Long writerId = signupForMatch("memo-writer", "01011110963", "M");
        updateAccount("update tb_user set login_id = 'memo-writer' where user_id = ?", writerId); // 쓴 관리자 아이디가 나오는지 보기 위해
        String member = uuidOf(memberId);
        String memos = "/v1/admin/members/" + member + "/memos";
        String secret = "사진 & <b>교체</b> 안내함";
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        Map<String, String> asWriter = Map.of("X-User-Role", "ROLE_MANAGER");

        Result written = asUser("POST", memos, Map.of("content", secret), writerId, uuidOf(writerId), asWriter);
        assertThat(written.status()).as("쓰기 응답: %s", written.body()).isEqualTo(200);
        assertThat(written.body().path("data").path("writtenBy").asString()).isEqualTo("memo-writer");
        long memoId = written.body().path("data").path("memoId").asLong();
        assertThat(jdbc.queryForObject("select content from tb_member_memo where memo_id = ?", String.class, memoId)).as("암호화").doesNotContain("안내함");
        assertThat(asUser("POST", memos, Map.of("content", "두 번째"), writerId, uuidOf(writerId), asWriter).status()).isEqualTo(200);

        JsonNode list = asManager("GET", memos, null).body().path("data");
        assertThat(list.path("totalElements").asLong()).isEqualTo(2);
        assertThat(list.path("content").get(0).path("content").asString()).as("최근 순").isEqualTo("두 번째");
        JsonNode first = list.path("content").get(1);
        assertThat(first.path("content").asString()).as("원래 글자 그대로").isEqualTo(secret);
        assertThat(first.path("writtenBy").asString()).isEqualTo("memo-writer");
        assertThat(first.path("deletable").asBoolean()).as("다른 매니저").isFalse();
        assertThat(asSuper("GET", memos, null).body().path("data").path("content").get(1).path("deletable").asBoolean()).isTrue();

        // 회원과 분석가는 볼 수 없고, 회원용 API 와 관리자 회원 상세에도 나오지 않는다
        assertThat(asUser("GET", memos, null, memberId, member, asMember).status()).isEqualTo(403);
        assertThat(asAnalyst(memos).status()).isEqualTo(403);
        for (String path : List.of("/v1/members/me", "/v1/notifications", "/v1/inquiries", "/v1/friends", "/v1/chat-rooms")) {
            Result own = asUser("GET", path, null, memberId, member, asMember);
            assertThat(own.status()).as(path).isEqualTo(200);
            assertThat(own.body().toString()).as(path).doesNotContain("안내함", "두 번째", "memo-writer\"");
        }
        assertThat(asManager("GET", "/v1/admin/members/" + uuidOf(otherId) + "/memos", null).body().path("data").path("totalElements").asLong()).as("다른 회원").isZero();

        // 삭제
        assertThat(asManager("DELETE", memos + "/" + memoId, null).status()).as("다른 매니저").isEqualTo(403);
        assertThat(asAdmin("DELETE", memos + "/" + memoId, null).status()).as("다른 관리자").isEqualTo(403);
        assertThat(asSuper("DELETE", "/v1/admin/members/" + uuidOf(otherId) + "/memos/" + memoId, null).code()).as("다른 회원의 주소").isEqualTo("AUTH-404-10");
        assertThat(together(List.of(
                () -> asUser("DELETE", memos + "/" + memoId, null, writerId, uuidOf(writerId), asWriter),
                () -> asSuper("DELETE", memos + "/" + memoId, null)))).as("동시에 지우면 하나만").containsExactlyInAnyOrder(200, 404);
        assertThat(count("select count(*) from tb_member_memo where user_id = ?", memberId)).isEqualTo(1);

        // 99개일 때 동시에 3개
        String encrypted = jdbc.queryForObject("select content from tb_member_memo where user_id = ?", String.class, memberId);
        for (int i = 0; i < 98; i++) {
            jdbc.update("insert into tb_member_memo (user_id, content, written_by, written_at) values (?, ?, ?, ?)", memberId, encrypted, writerId, java.time.LocalDateTime.now());
        }
        assertThat(together(List.of(
                () -> asManager("POST", memos, Map.of("content", "하나")),
                () -> asManager("POST", memos, Map.of("content", "둘")),
                () -> asManager("POST", memos, Map.of("content", "셋"))))).containsExactlyInAnyOrder(200, 409, 409);
        assertThat(asManager("POST", memos, Map.of("content", "넷")).code()).isEqualTo("AUTH-409-19");
        assertThat(asManager("GET", memos + "?size=100", null).body().path("data").path("content").size()).isEqualTo(100);
        assertThat(asManager("GET", "/v1/admin/members/no-such-member/memos", null).code()).isEqualTo("AUTH-404-01");
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Autowired
    com.nova.anonymousplanet.auth.member.service.WithdrawnMemberCleaner withdrawnMemberCleaner;

    @Autowired
    com.nova.anonymousplanet.auth.storage.FileStorage fileStorage;

    @Autowired
    com.nova.anonymousplanet.auth.member.service.NotificationService notificationService;

    private JsonNode notificationsOf(Long userId, String query) throws Exception {
        Result result = asUser("GET", "/v1/notifications" + query, null, userId, uuidOf(userId), Map.of("X-User-Role", "ROLE_USER"));
        assertThat(result.status()).as("알림 응답: %s", result.body()).isEqualTo(200);
        return result.body().path("data");
    }

    @Test
    @DisplayName("채팅 사진과 신고 증거: 사진은 두 사람만 보고, 신고하면 최근 50개가 저장되어 관리자가 보며, 채팅방은 사라진다")
    void chatImageAndReport() throws Exception {
        Long meId = signupForMatch("evidence-me", "01011110811", "F");
        Long otherId = signupForMatch("evidence-other", "01011110812", "M");
        Long strangerId = signupForMatch("evidence-stranger", "01011110813", "M");
        String me = uuidOf(meId);
        String other = uuidOf(otherId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        introduce(meId, otherId);
        long requestId = asUser("POST", "/v1/friend-requests", Map.of("userUuid", other), meId, me, asMember).body().path("data").path("requestId").asLong();
        assertThat(asUser("POST", "/v1/friend-requests/" + requestId + "/accept", null, otherId, other, asMember).status()).isEqualTo(200);
        String room = "/v1/chat-rooms/" + asUser("GET", "/v1/chat-rooms", null, meId, me, asMember).body().path("data").get(0).path("roomId").asLong();
        for (int i = 1; i <= 51; i++) {
            assertThat(asUser("POST", room + "/messages", Map.of("content", "글 & " + i), meId, me, asMember).status()).isEqualTo(200);
        }

        assertThat(sendImage(room, "아님".getBytes(StandardCharsets.UTF_8), otherId, other).code()).isEqualTo("AUTH-400-09");
        assertThat(sendImage(room, TestImages.png(20, 10), strangerId, uuidOf(strangerId)).code()).isEqualTo("AUTH-404-07");
        Result sent = sendImage(room, TestImages.png(20, 10), otherId, other);
        assertThat(sent.status()).as("사진 보내기: %s", sent.body()).isEqualTo(200);
        String imageUrl = sent.body().path("data").path("imageUrl").asString();
        assertThat(sent.body().path("data").path("content").isNull()).isTrue();
        String imagePath = imageUrl.replace("/api/auth", "");
        assertThat(imageStatus(imagePath, meId, me, "ROLE_USER")).isEqualTo(200);
        assertThat(imageStatus(imagePath, strangerId, uuidOf(strangerId), "ROLE_USER")).isEqualTo(404);

        // 먼저 차단해서 채팅방이 닫힌 뒤에 신고해도 대화가 저장된다
        assertThat(asUser("POST", "/v1/blocks", Map.of("userUuid", other), meId, me, asMember).status()).isEqualTo(200);
        assertThat(report(other, meId, me).status()).isEqualTo(200);
        assertThat(imageStatus(imagePath, meId, me, "ROLE_USER")).as("채팅방이 사라지면 사진도 볼 수 없다").isEqualTo(404);
        long reportId = jdbc.queryForObject("select max(report_id) from tb_user_report", Long.class);
        String admin = "/v1/admin/reports/" + reportId;
        assertThat(asManager("GET", admin, null).body().path("data").path("chatMessageCount").asLong()).isEqualTo(50);
        JsonNode evidence = asManager("GET", admin + "/messages", null).body().path("data");
        assertThat(evidence.size()).isEqualTo(50);
        assertThat(evidence.get(0).path("content").asString()).as("오래된 것부터, 앞의 2개는 빠진다").isEqualTo("글 & 3");
        assertThat(evidence.get(0).path("fromReported").asBoolean()).isFalse();
        assertThat(evidence.get(49).path("fromReported").asBoolean()).isTrue();
        assertThat(imageStatus(evidence.get(49).path("imageUrl").asString().replace("/api/auth", ""), 999L, "manager-uuid", "ROLE_MANAGER")).isEqualTo(200);
        assertThat(asUser("GET", admin + "/messages", null, meId, me, asMember).status()).as("회원은 볼 수 없다").isEqualTo(403);

        // 대화한 적이 없는 신고
        assertThat(report(other, strangerId, uuidOf(strangerId)).status()).isEqualTo(200);
        long emptyId = jdbc.queryForObject("select max(report_id) from tb_user_report", Long.class);
        assertThat(asManager("GET", "/v1/admin/reports/" + emptyId + "/messages", null).body().path("data").size()).isZero();
        assertThat(asManager("GET", "/v1/admin/reports/999999/messages", null).code()).isEqualTo("AUTH-404-03");
    }

    private Result sendImage(String room, byte[] image, Long userId, String userUuid) throws Exception {
        String boundary = "nova-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.png\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(image);
        body.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + room + "/images"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString()).header("X-User-Uuid", userUuid).header("X-User-Role", "ROLE_USER")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return new Result(response.statusCode(), JSON.readTree(response.body()));
        }
    }

    /** 200 이면 JPEG 인지도 확인한다 */
    private int imageStatus(String path, Long userId, String userUuid, String role) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Gateway-Secret", GATEWAY_SECRET)
                .header("X-User-Id", userId.toString()).header("X-User-Uuid", userUuid).header("X-User-Role", role).build();
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 200) {
                assertThat(response.headers().firstValue("Content-Type")).hasValue("image/jpeg");
                assertThat(response.body()).startsWith(0xFF, 0xD8, 0xFF);
            }
            return response.statusCode();
        }
    }

    private void introduce(Long userId, Long targetId) {
        jdbc.update("""
                insert into tb_user_recommendation (user_id, target_user_id, recommended_on, sort_order, total_score, hobby_score, age_score, region_score, lifestyle_score, random_yn)
                values (?, ?, '2026-01-01', 1, 100, 40, 25, 20, 15, 'N')
                """, userId, targetId);
    }

    private List<String> friendUuids(Long userId, String userUuid) throws Exception {
        Result result = asUser("GET", "/v1/friends", null, userId, userUuid, Map.of("X-User-Role", "ROLE_USER"));
        assertThat(result.status()).as("친구 목록 응답: %s", result.body()).isEqualTo(200);
        List<String> uuids = new java.util.ArrayList<>();
        result.body().path("data").forEach(friend -> uuids.add(friend.path("member").path("userUuid").asString()));
        return uuids;
    }

    private List<Integer> together(List<java.util.concurrent.Callable<Result>> calls) throws Exception {
        List<Integer> statuses = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(calls.size())) {
            for (var done : pool.invokeAll(calls)) {
                statuses.add(done.get().status());
            }
        }
        return statuses;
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

    private List<String> memberUuids(String query) throws Exception {
        Result result = asAdmin("GET", "/v1/admin/members" + query, null); // 매니저에게는 맞선 회원이 나오지 않는다
        assertThat(result.status()).as("목록 응답: %s", result.body()).isEqualTo(200);
        List<String> uuids = new java.util.ArrayList<>();
        result.body().path("data").path("content").forEach(member -> uuids.add(member.path("userUuid").asString()));
        return uuids;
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
    @DisplayName("회원 통계: 분석가도 보고, 가입·정지·탈퇴가 숫자에 맞게 반영되며, 관리자는 세지 않는다. 분석가는 다른 관리자 API는 403")
    void memberStatistics() throws Exception {
        JsonNode before = statistics("/members");
        signupAndActivate("stat_1@example.com", "01011110201", "ci-stat-1");
        Long first = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        signupAndActivate("stat_2@example.com", "01011110202", "ci-stat-2");
        Long second = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        updateAccount("update tb_user set status_code = 'SUSPENDED', last_login_at = '2020-01-01' where user_id = ?", first);
        updateAccount("update tb_user set status_code = 'WITHDRAWN' where user_id = ?", second);

        JsonNode after = statistics("/members");
        assertThat(increase(before, after, "todaySignups")).as("탈퇴한 사람도 가입자로 센다").isEqualTo(2);
        assertThat(increase(before, after, "totalMembers")).isEqualTo(1);
        assertThat(increase(before, after, "suspendedMembers")).isEqualTo(1);
        assertThat(increase(before, after, "recentLoginMembers")).isZero();
        assertThat(after.path("totalMembers").asLong()).isEqualTo(jdbc.queryForObject(
                "select count(*) from tb_user where role_code = 'ROLE_USER' and status_code <> 'WITHDRAWN'", Long.class));
        for (String group : List.of("genders", "ageGroups")) {
            long sum = 0;
            for (JsonNode row : after.path(group)) {
                sum += row.path("count").asLong();
            }
            assertThat(sum).as(group).isEqualTo(after.path("totalMembers").asLong());
        }

        updateAccount("update tb_user set created_at = ? where user_id = ?", java.time.LocalDateTime.now().minusDays(3), first);
        JsonNode days = statistics("/signups?days=7");
        assertThat(days.size()).isEqualTo(7);
        assertThat(days.get(3).path("count").asLong()).as("3일 전").isPositive();
        assertThat(days.get(6).path("count").asLong()).as("오늘").isEqualTo(statistics("/members").path("todaySignups").asLong());

        assertThat(asAnalyst("/v1/admin/members").status()).isEqualTo(403);
        assertThat(asAnalyst("/v1/admin/signup-limit").status()).isEqualTo(403);
    }

    @Test
    @DisplayName("매칭 통계: 소개·요청 결과·점수 구간·일별 수를 실제 DB 에서 센다")
    void matchingStatistics() throws Exception {
        JsonNode before = statistics("/matching?days=7");
        JsonNode dayBefore = statistics("/matching/daily?days=7").get(6);
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        // 회원 990000 이 받은 소개와 보낸 요청. 표에 외래 키가 없어 없는 회원 번호를 쓴다
        Object[][] rows = {
                {100, "PENDING", null}, {99, "ACCEPTED", now}, {5, "ENDED", now}, {5, "ENDED", null}, {50, "REJECTED", null}, {50, "CANCELLED", null}, {50, null, null}};
        for (int i = 0; i < rows.length; i++) {
            jdbc.update("""
                    insert into tb_user_recommendation (user_id, target_user_id, recommended_on, sort_order, total_score, hobby_score, age_score, region_score, lifestyle_score, random_yn, viewed_at)
                    values (990000, ?, ?, 1, ?, 0, 0, 0, 0, 'N', ?)
                    """, 990001 + i, today, rows[i][0], i < 2 ? now : null);
            if (rows[i][1] != null) {
                jdbc.update("insert into tb_friend_request (mode_code, requester_user_id, receiver_user_id, status_code, requested_at, accepted_at) values ('DATING', 990000, ?, ?, ?, ?)",
                        990001 + i, rows[i][1], now, rows[i][2]);
            }
        }
        // 친구찾기의 요청은 매칭 통계에 들어가지 않는다
        jdbc.update("insert into tb_friend_request (mode_code, requester_user_id, receiver_user_id, status_code, requested_at, accepted_at) values ('FRIEND', 990000, 990001, 'ACCEPTED', ?, ?)", now, now);
        // 소개 없이 오래전에 보낸 요청은 90일 통계에만 "기간 만료"로 들어간다
        JsonNode longBefore = statistics("/matching?days=90");
        jdbc.update("insert into tb_friend_request (mode_code, requester_user_id, receiver_user_id, status_code, requested_at) values ('DATING', 990000, 990099, 'PENDING', ?)", now.minusDays(20));

        JsonNode after = statistics("/matching?days=7");
        assertThat(increases(before.path("recommendations"), after.path("recommendations"), "total", "viewed", "requested")).containsExactly(7L, 2L, 6L);
        assertThat(increases(before.path("friendRequests"), after.path("friendRequests"),
                "total", "accepted", "rejected", "pending", "expired", "cancelled", "separated")).containsExactly(6L, 2L, 1L, 1L, 0L, 1L, 1L);
        assertThat(increases(before.path("scores").get(9), after.path("scores").get(9), "recommendations", "requests", "friends")).as("90~100점").containsExactly(2L, 2L, 1L);
        assertThat(increases(before.path("scores").get(0), after.path("scores").get(0), "recommendations", "requests", "friends")).as("0~9점").containsExactly(2L, 2L, 1L);
        assertThat(increases(longBefore.path("friendRequests"), statistics("/matching?days=90").path("friendRequests"), "total", "expired")).containsExactly(1L, 1L);
        assertThat(increases(dayBefore, statistics("/matching/daily?days=7").get(6), "recommendations", "requests", "friends")).containsExactly(7L, 6L, 2L);

        jdbc.update("delete from tb_friend_request where requester_user_id = 990000");
        jdbc.update("delete from tb_user_recommendation where user_id = 990000");
    }

    @Test
    @DisplayName("가입 승인제: 대기 회원은 로그인만 되고 소개·친구·신고가 막히며, 반려 → 다시 신청 → 승인을 거쳐 정상이 된다")
    void signupApproval() throws Exception {
        String setting = "/v1/admin/signup-approval";
        Map<String, String> managerRole = Map.of("X-User-Role", "ROLE_MANAGER");
        assertThat(asUser("PUT", setting, Map.of("required", true), 9_005L, "test-manager", managerRole).status()).as("매니저는 켤 수 없음").isEqualTo(403);
        assertThat(asAdmin("PUT", setting, Map.of("required", true)).status()).isEqualTo(200);
        try {
            Result signup = signup("wait@example.com", "01011110501", "ci-wait");
            assertThat(signup.status()).as("가입 응답: %s", signup.body()).isEqualTo(200);
            Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
            String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
            assertThat(statusOf(userId)).isEqualTo("PENDING");
            assertThat(serviceMode(userId)).isEqualTo("NONE");

            Result login = login("wait@example.com", "wait-phone");
            assertThat(login.status()).isEqualTo(200);
            assertThat(redis.opsForHash().values("refresh:" + uuid)).as("게이트웨이가 읽는 세션 상태").allMatch(value -> value.toString().contains("PENDING"));
            Map<String, String> waiting = Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING");
            for (String path : List.of("/v1/recommendations", "/v1/recommendations/" + uuid, "/v1/friend-requests?direction=RECEIVED", "/v1/friends", "/v1/blocks")) {
                assertThat(asUser("GET", path, null, userId, uuid, waiting).code()).as(path).isEqualTo("AUTH-403-08");
            }
            for (String path : List.of("/v1/friend-requests", "/v1/blocks")) {
                assertThat(asUser("POST", path, Map.of(), userId, uuid, waiting).code()).as(path).isEqualTo("AUTH-403-08");
            }
            assertThat(report("someone", userId, uuid, "PENDING").code()).as("신고").isEqualTo("AUTH-403-08");
            assertThat(asUser("GET", "/v1/members/me", null, userId, uuid, waiting).status()).as("프로필은 볼 수 있음").isEqualTo(200);

            assertThat(membersBy("WAITING")).contains(uuid);
            assertThat(membersBy("REJECTED")).doesNotContain(uuid);
            assertThat(membersBy("APPROVED")).isNotEmpty().doesNotContain(uuid);
            String member = "/v1/admin/members/" + uuid;
            assertThat(asAdmin("POST", member + "/suspend", Map.of("reason", "사유")).code()).isEqualTo("AUTH-409-16");

            assertThat(asUser("POST", member + "/reject", Map.of("reason", "얼굴이 보이는 사진 & 소개"), 9_005L, "test-manager", managerRole).status()).isEqualTo(200);
            assertThat(membersBy("REJECTED")).contains(uuid);
            JsonNode detail = asAdmin("GET", member, null).body().path("data");
            assertThat(detail.path("summary").path("approval").asString()).isEqualTo("REJECTED");
            assertThat(detail.path("rejectedReason").asString()).isEqualTo("얼굴이 보이는 사진 & 소개");
            JsonNode mine = asUser("GET", "/v1/members/me/approval", null, userId, uuid, waiting).body().path("data");
            assertThat(mine.path("approval").asString()).isEqualTo("REJECTED");
            assertThat(mine.path("rejectedReason").asString()).isEqualTo("얼굴이 보이는 사진 & 소개");
            assertThat(asUser("POST", "/v1/members/me/approval", null, userId, uuid, waiting).body().path("data").path("approval").asString()).isEqualTo("WAITING");
            assertThat(membersBy("WAITING")).contains(uuid);

            assertThat(asUser("POST", member + "/approve", null, 9_005L, "test-manager", managerRole).status()).isEqualTo(200);
            assertThat(statusOf(userId)).isEqualTo("NORMAL");
            assertThat(serviceMode(userId)).isEqualTo("MATCH");
            assertThat(refresh(login.token().path("refreshToken").asString()).status()).as("옛 상태가 담긴 세션은 끊는다").isEqualTo(401);
            assertThat(asAdmin("POST", member + "/approve", null).code()).isEqualTo("AUTH-409-15");
            assertThat(asUser("GET", "/v1/friends", null, userId, uuid, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "NORMAL")).status()).isEqualTo(200);
        } finally {
            asAdmin("PUT", setting, Map.of("required", false));
        }
        signupAndActivate("nowait@example.com", "01011110502", "ci-nowait");
        assertThat(statusOf(jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class))).as("끄면 바로 정상").isEqualTo("NORMAL");
    }

    @Test
    @DisplayName("관리자 할 일 개수: 기다리는 신고·승인·영구 정지 검토만 세고, 끝난 것과 반려·취소한 것은 빼며, 분석가와 회원은 403")
    void adminTodos() throws Exception {
        JsonNode before = todos();
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        // 신고·제재 표에는 외래 키가 없어 없는 회원 번호를 쓴다
        String[] statuses = {"RECEIVED", "RECEIVED", "REVIEWED", "ACCEPTED", "REJECTED"};
        for (int i = 0; i < statuses.length; i++) {
            jdbc.update("insert into tb_user_report (reporter_user_id, reported_user_id, reason_code, status_code) values (980000, ?, 'SPAM', ?)", 980001 + i, statuses[i]);
        }
        Object[][] sanctions = {{"PERMANENT_REVIEW", null}, {"PERMANENT_REVIEW", now}, {"PERMANENT", null}, {"SUSPENSION", null}};
        for (int i = 0; i < sanctions.length; i++) {
            jdbc.update("""
                    insert into tb_user_sanction (user_id, report_id, violation_code, points, total_points, type_code, started_at, cancelled_at)
                    values (980000, ?, 'SPAM', 1, 1, ?, ?, ?)
                    """, 980001 + i, sanctions[i][0], now, sanctions[i][1]);
        }
        Long waitingId = signupForMatch("todo-waiting", "01011110901", "F");
        Long rejectedId = signupForMatch("todo-rejected", "01011110902", "F");
        updateAccount("update tb_user set status_code = 'PENDING' where user_id in (?, ?)", waitingId, rejectedId);
        jdbc.update("update tb_user_profile set rejected_at = ? where user_id = ?", now, rejectedId);
        try {
            assertThat(increases(before, todos(), "receivedReports", "reviewedReports", "waitingApprovals", "permanentReviews")).containsExactly(2L, 1L, 1L, 1L);
            JsonNode manager = asManager("GET", "/v1/admin/todos", null).body().path("data");
            assertThat(manager.has("receivedReports")).isTrue();
            assertThat(manager.has("reviewedReports") || manager.has("permanentReviews")).as("매니저: %s", manager).isFalse();
            assertThat(asAnalyst("/v1/admin/todos").status()).isEqualTo(403);
            assertThat(asUser("GET", "/v1/admin/todos", null, waitingId, uuidOf(waitingId), Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(403);
        } finally {
            jdbc.update("delete from tb_user_report where reporter_user_id = 980000");
            jdbc.update("delete from tb_user_sanction where user_id = 980000");
            jdbc.update("update tb_user_profile set rejected_at = null where user_id = ?", rejectedId);
            updateAccount("update tb_user set status_code = 'NORMAL' where user_id in (?, ?)", waitingId, rejectedId);
        }
    }

    private JsonNode todos() throws Exception {
        Result result = asSuper("GET", "/v1/admin/todos", null);
        assertThat(result.status()).as("할 일 응답: %s", result.body()).isEqualTo(200);
        return result.body().path("data");
    }

    private String statusOf(Long userId) {
        return jdbc.queryForObject("select status_code from tb_user where user_id = ?", String.class, userId);
    }

    private List<String> membersBy(String approval) throws Exception {
        List<String> uuids = new java.util.ArrayList<>();
        asAdmin("GET", "/v1/admin/members?size=100&approval=" + approval, null).body().path("data").path("content")
                .forEach(row -> uuids.add(row.path("userUuid").asString()));
        return uuids;
    }

    private static List<Long> increases(JsonNode before, JsonNode after, String... fields) {
        return java.util.Arrays.stream(fields).map(field -> increase(before, after, field)).toList();
    }

    private JsonNode statistics(String path) throws Exception {
        Result result = asAnalyst("/v1/admin/statistics" + path);
        assertThat(result.status()).as("통계 응답: %s", result.body()).isEqualTo(200);
        return result.body().path("data");
    }

    private Result asAnalyst(String path) throws Exception {
        return asUser("GET", path, null, 9_004L, "test-analyst", Map.of("X-User-Role", "ROLE_ANALYST"));
    }

    private static long increase(JsonNode before, JsonNode after, String field) {
        return after.path(field).asLong() - before.path(field).asLong();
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
    org.springframework.beans.factory.config.AutowireCapableBeanFactory beanFactory;

    @Autowired
    org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Autowired
    com.nova.anonymousplanet.auth.member.service.ChatService chatService;

    @Autowired
    com.nova.anonymousplanet.auth.member.service.RecommendationService recommendationService;

    @Test
    @DisplayName("샘플 데이터: 한 번만 만들고, 만든 값을 서비스가 읽을 수 있으며, 실패하면 데이터와 사진이 남지 않는다")
    void sampleData() throws IOException {
        var creator = beanFactory.createBean(com.nova.anonymousplanet.auth.member.sample.SampleDataCreator.class);
        long users = count("SELECT COUNT(*) FROM tb_user");
        long files = fileCount();
        String samples = "SELECT COUNT(*) FROM tb_user u JOIN tb_user_profile p ON p.user_id = u.user_id WHERE u.ci_hash IN (%s)"
                .formatted(java.util.stream.IntStream.rangeClosed(1, 60)
                        .mapToObj(i -> "'" + encryptionProvider.hashForSearch("sample-ci-%02d".formatted(i)) + "'")
                        .collect(java.util.stream.Collectors.joining(",")));

        // 다른 테스트에 섞이지 않게 확인한 뒤 되돌린다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            creator.create(PASSWORD);
            userRepository.flush();
            creator.create(PASSWORD); // 이미 있으므로 다시 만들지 않는다
            assertThat(count("SELECT COUNT(*) FROM tb_user")).isEqualTo(users + 64);
            assertThat(count(samples + " AND u.status_code = 'NORMAL'")).isEqualTo(48);
            assertThat(count(samples + " AND u.status_code = 'PENDING'")).isEqualTo(7);
            assertThat(count(samples + " AND u.status_code = 'SUSPENDED'")).isEqualTo(3);
            assertThat(count(samples + " AND u.status_code = 'WITHDRAWN'")).isEqualTo(2);
            assertThat(count(samples.replace("COUNT(*)", "COUNT(DISTINCT CAST(u.created_at AS DATE))"))).as("가입한 날짜 수").isGreaterThan(12);
            assertThat(count(samples + " AND u.created_at > ?", java.time.LocalDateTime.now())).as("앞날에 가입한 회원").isZero();
            assertThat(count("SELECT COUNT(*) FROM tb_chat_message WHERE sent_at > ?", java.time.LocalDateTime.now())).as("앞날에 보낸 대화").isZero();

            assertThat(count("SELECT COUNT(*) FROM tb_user_recommendation WHERE total_score > 100")).as("100점이 넘는 소개").isZero();

            for (int i = 1; i <= 4; i++) { // 직접 로그인해 볼 회원
                var member = userRepository.findByEmailHash(encryptionProvider.hashForSearch("member0" + i + "@example.com")).orElseThrow();
                assertThat(encryptionProvider.decrypt(member.getPrivacy().getEmail())).isEqualTo("member0" + i + "@example.com");
                var rooms = chatService.getRooms(member.getId(), com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING);
                assertThat(rooms).hasSize(1);
                assertThat(rooms.getFirst().unreadCount()).isEqualTo(1);
                assertThat(rooms.getFirst().lastMessage().content()).isEqualTo("다음에 같이 가실래요?");
                assertThat(recommendationService.getToday(member.getId())).as("오늘 소개").isNotEmpty();
            }
        });

        assertThat(count("SELECT COUNT(*) FROM tb_user")).isEqualTo(users);
        assertThat(fileCount()).as("되돌리면 파일도 지운다").isEqualTo(files);
    }

    private static long fileCount() throws IOException {
        try (var paths = Files.walk(IMAGE_DIR)) {
            return paths.filter(Files::isRegularFile).count();
        }
    }

    @Autowired
    com.nova.anonymousplanet.auth.service.MemberAccountService memberAccountService;

    @Autowired
    org.springframework.context.ApplicationEventPublisher events;

    @Test
    @DisplayName("내부 계정 API: 다른 서비스가 부르면 정지와 로그아웃이 함께 되고 이벤트가 나간다. 게이트웨이를 거친 요청은 403, 탈퇴하지 않은 회원의 삭제는 409")
    void internalAccountApi() throws Exception {
        List<String> sent = new CopyOnWriteArrayList<>();
        doAnswer(invocation -> sent.add(invocation.getArgument(0, OutboxMessage.class).topic() + invocation.getArgument(0, OutboxMessage.class).payload()))
                .when(outboxMessageSender).send(any());
        assertThat(signup("internal@example.com", "01011110997", "ci-internal").status()).isEqualTo(200);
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
        assertThat(copyOf(userId, "account_status_code")).isEqualTo("SUSPENDED");
        assertThat(redis.hasKey("refresh:" + uuid)).as("바로 로그아웃된다").isFalse();
        assertThat(internal("nova-member-service", "GET", "/" + userId + "/detail", null, userId, uuid).body().path("suspendedReason").asString())
                .as("서비스끼리는 특수문자를 바꾸지 않는다").isEqualTo("욕설 & 비방");
        assertThat(internal("nova-member-service", "POST", "/" + userId + "/purge", Map.of("withdrawnBefore", "2099-01-01 00:00:00", "releaseIdentity", true), userId, uuid).status()).isEqualTo(409);

        assertThat(internal("nova-member-service", "POST", "/" + userId + "/resume", null, userId, uuid).status()).isEqualTo(200);
        assertThat(copyOf(userId, "account_status_code")).isEqualTo("NORMAL");
        assertThat(internal("nova-member-service", "PUT", "/me/address", Map.of("city", "부산", "district", "해운대구"), userId, uuid).status()).isEqualTo(200);
        assertThat(internal("nova-member-service", "GET", "/me", null, userId, uuid).body().path("city").asString()).isEqualTo("부산");

        List<String> topics = List.of("nova.account.login.v1", "nova.account.status-change.v1", "nova.account.address-change.v1");
        for (int i = 0; i < 150 && !topics.stream().allMatch(topic -> sent.stream().anyMatch(message -> isAccountEvent(message, topic, userId))); i++) {
            Thread.sleep(100); // OutboxRelay 가 1초마다 보낸다
        }
        assertThat(topics).allMatch(topic -> sent.stream().anyMatch(message -> isAccountEvent(message, topic, userId)));
        assertThat(sent).filteredOn(message -> message.startsWith("nova.account.address")).as("주소 원래 값은 보내지 않는다").noneMatch(message -> message.contains("부산"));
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
    @DisplayName("계정 사본: 가입·로그인·주소 변경·정지·해제·기간 만료·신고·탈퇴마다 프로필의 사본이 원본과 같다")
    void accountCopyFollowsAccount() throws Exception {
        Long meId = signupForMatch("copy-me", "01011110993", "F");
        Long otherId = signupForMatch("copy-other", "01011110994", "M");
        String me = uuidOf(meId);
        accountCopiesAreSame();
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("NORMAL");
        assertThat(copyOf(meId, "user_uuid")).isEqualTo(me);

        assertThat(asAdmin("POST", "/v1/admin/members/" + me + "/suspend", Map.of("reason", "검사")).status()).isEqualTo(200);
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("SUSPENDED");
        accountCopiesAreSame();
        assertThat(asAdmin("POST", "/v1/admin/members/" + me + "/resume", null).status()).isEqualTo(200);
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("NORMAL");
        accountCopiesAreSame();

        // 기간이 끝난 정지: 매시간 작업
        updateAccount("update tb_user set status_code = 'SUSPENDED', suspended_until = ? where user_id = ?", java.time.LocalDateTime.now().minusDays(1), meId);
        userSuspensionService.releaseExpired();
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("NORMAL");
        accountCopiesAreSame();

        // 오랜만에 로그인하면서 기간이 끝난 정지도 풀린다
        updateAccount("update tb_user set status_code = 'SUSPENDED', suspended_until = ?, last_login_at = '2026-01-01' where user_id = ?", java.time.LocalDateTime.now().minusDays(1), meId);
        assertThat(login("copy-me@example.com", "phone").status()).isEqualTo(200);
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("NORMAL");
        assertThat(copyOf(meId, "last_login_at").toString()).doesNotStartWith("2026-01-01");
        accountCopiesAreSame();

        Object city = copyOf(meId, "city");
        String nickname = (String) copyOf(meId, "nickname");
        assertThat(asUser("PATCH", "/v1/members/me/profile", Map.of("basic", Map.of("nickname", nickname, "city", "부산", "district", "중구")), meId, me,
                Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(200);
        assertThat(copyOf(meId, "city")).isNotEqualTo(city);
        accountCopiesAreSame();

        // 신고 횟수는 두 곳 모두 1만 오른다
        Object before = copyOf(meId, "report_count");
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(tx -> memberAccountService.increaseReportCount(meId));
        assertThat(((Number) copyOf(meId, "report_count")).intValue()).isEqualTo(((Number) before).intValue() + 1);
        accountCopiesAreSame();

        // 계정이 저장되지 않으면 사본도 취소된다. 트랜잭션 밖에서는 바꿀 수 없다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            memberAccountService.increaseReportCount(otherId);
            events.publishEvent(new com.nova.anonymousplanet.auth.service.AccountEvent.StatusChanged(otherId, com.nova.anonymousplanet.core.constant.UserStatusCode.SUSPENDED, null));
            tx.setRollbackOnly();
        });
        assertThat(copyOf(otherId, "account_status_code")).isEqualTo("NORMAL");
        assertThatThrownBy(() -> events.publishEvent(new com.nova.anonymousplanet.auth.service.AccountEvent.LoggedIn(otherId, null)))
                .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
        accountCopiesAreSame();

        assertThat(asUser("POST", "/v1/members/me/withdraw", Map.of("password", PASSWORD), meId, me, Map.of()).status()).isEqualTo(200);
        assertThat(copyOf(meId, "account_status_code")).isEqualTo("WITHDRAWN");
        assertThat(copyOf(meId, "withdrawn_at")).isNotNull();
        accountCopiesAreSame();
    }

    private Object copyOf(Long userId, String column) {
        return jdbc.queryForMap("select * from tb_user_profile where user_id = ?", userId).get(column);
    }
}
