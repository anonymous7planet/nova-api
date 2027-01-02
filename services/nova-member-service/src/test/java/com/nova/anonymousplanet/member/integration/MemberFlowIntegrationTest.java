package com.nova.anonymousplanet.member.integration;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.support.JdbcAccountClient;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.image.TestImages;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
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
                "spring.kafka.consumer.group-id=nova-member-service",
                "spring.kafka.listener.auto-startup=false", // Kafka 없이 띄운다
                "spring.jpa.hibernate.naming.physical-strategy=org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl",
                "nova.security.x-gateway-secret=" + MemberFlowIntegrationTest.GATEWAY_SECRET,
                "nova.security.allowed-ips=127.0.0.1,::1",
                "spring.flyway.locations=classpath:db/migration,classpath:db/accounttest", // 계정 표(테스트 전용)
        })
class MemberFlowIntegrationTest {
    @org.springframework.boot.test.context.TestConfiguration
    static class Accounts {

        /** 앱이 만든 Feign 클라이언트를 테스트 DB 를 쓰는 구현으로 바꾼다 */
        @org.springframework.context.annotation.Bean
        static org.springframework.beans.factory.config.BeanPostProcessor testAccountClient(org.springframework.beans.factory.BeanFactory beans) {
            return new org.springframework.beans.factory.config.BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    return bean instanceof AccountInternalClient
                            ? new JdbcAccountClient(beans.getBean(JdbcTemplate.class), beans.getBean(EncryptionProvider.class)) : bean;
                }
            };
        }
    }

    @DynamicPropertySource
    static void testKeys(DynamicPropertyRegistry properties) throws NoSuchAlgorithmException {
        properties.add("nova.secret.encryption.key", () -> "test-encryption-key-0123456789ab"); // 정확히 32바이트
        properties.add("nova.secret.encryption.salt", () -> "test-salt-0123456789");
        properties.add("nova.storage.profile-image.dir", () -> IMAGE_DIR.toString());
        properties.add("nova.auth.withdrawal.purge-after", () -> "6m"); // 탈퇴 회원 개인정보 삭제까지 확인
        properties.add("nova.auth.report-evidence.purge-after", () -> "2y");
        properties.add("nova.auth.guest-inquiry.purge-after", () -> "1y");
    }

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
    com.nova.anonymousplanet.member.service.DailyNotificationSender dailyNotificationSender;

    @Autowired
    com.nova.anonymousplanet.member.service.ServiceModeService serviceModeService;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    UserProfileRepository userProfileRepository;

    @MockitoBean
    OutboxMessageSender outboxMessageSender;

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
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + url.substring("/api/member".length())))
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
        assertThat(tooFew.body()).contains("MEMBER-400-01");
        assertThat(putImages(userId, uuid, 4, null).body()).as("소개팅/맞선은 증명사진이 필수").contains("MEMBER-400-17");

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
        assertThat(asUser("PUT", api + "0/id-photo", null, userId, uuid, asMember).code()).isEqualTo("MEMBER-404-02");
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
        assertThat(duplicate.code()).isEqualTo("MEMBER-409-01");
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

    private Result signup(Map<String, Object> body) throws Exception {
        createAccount(body);
        Result profile = createProfile(body);
        if (profile.status() == 200) { // 가입할 때 받지 않는 나머지 항목을 채운다
            Long userId = userIdOf(body.get("email").toString());
            profile = asUser("PUT", "/v1/members/me/profile", body, userId, uuidOf(userId), Map.of("X-User-Role", "ROLE_USER"));
        }
        return profile;
    }

    /** 켜면 새 계정이 승인 대기로 만들어진다 (auth 의 가입 승인제) */
    private boolean approvalRequired;

    private void withdraw(Long userId) {
        updateAccount("update tb_user set status_code = 'WITHDRAWN', active_yn = 'N', withdrawn_at = ? where user_id = ?", java.time.LocalDateTime.now(), userId);
        redis.delete("refresh:" + uuidOf(userId));
    }

    /** auth 의 계정 만들기를 흉내 낸다 */
    private void createAccount(Map<String, Object> body) {
        String email = body.get("email").toString();
        String ci = body.get("ci").toString();
        jdbc.update("insert into tb_user (user_uuid, email_hash, phone_number_hash, ci_hash, active_yn, location_agreed_yn, marketing_agreed_yn, privacy_agreed_yn,"
                        + " terms_agreed_yn, login_provider, password, report_count, role_code, birth_date, gender, status_code, created_at) values (?,?,?,?,'Y',?,?,?,?,'LOCAL','x',0,?,?,?,?,?)",
                java.util.UUID.randomUUID().toString(), encryptionProvider.hashForSearch(email), encryptionProvider.hashForSearch(body.get("phoneNumber").toString()),
                encryptionProvider.hashForSearch(ci), body.get("isLocationAgreed"), body.get("isMarketingAgreed"), body.get("isPrivacyAgreed"), body.get("isTermsAgreed"),
                "ROLE_USER", body.get("birthDate"), body.get("gender"), approvalRequired ? "PENDING" : "NORMAL", java.time.LocalDateTime.now());
        jdbc.update("insert into tb_user_privacy (user_id, email, name, phoneNumber, city, city_hash, district) values (?,?,?,?,?,?,?)", userIdOf(email),
                encryptionProvider.encrypt(email), encryptionProvider.encrypt(body.get("name").toString()), encryptionProvider.encrypt(body.get("phoneNumber").toString()),
                encryptionProvider.encrypt(body.get("city").toString()), encryptionProvider.hashForSearch(body.get("city").toString()),
                encryptionProvider.encrypt(body.get("district").toString()));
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
        for (int i = 0; i < 3; i++) {
            parts.writeBytes(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"photos\"; filename=\"p" + i + ".png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            parts.writeBytes(photo);
            parts.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        parts.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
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

    @Test
    @DisplayName("접속 기록: 하루 기록은 한 번만 남고, 늦게 온 옛 기록은 무시하며, 오래 접속하지 않은 회원을 찾는다")
    void accessRecord() throws Exception {
        assertThat(signup(signupBody("access@example.com", "01011110022", "ci-access")).status()).isEqualTo(200);
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        java.time.LocalDateTime old = java.time.LocalDateTime.now().minusDays(40);
        jdbc.update("update tb_user_profile set last_access_at = ?, account_status_code = 'NORMAL', inactive_notice_day = 23 where user_id = ?", old, userId);
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            assertThat(userProfileRepository.findInactive(java.time.LocalDateTime.now().minusDays(5))).contains(userId);
            userProfileRepository.recordAccess(userId, old.minusDays(1));
            userProfileRepository.recordAccess(userId, java.time.LocalDateTime.now());
            userProfileRepository.addAccessDay(userId, java.time.LocalDate.of(2027, 1, 2));
            userProfileRepository.addAccessDay(userId, java.time.LocalDate.of(2027, 1, 2));
            assertThat(userProfileRepository.findInactive(java.time.LocalDateTime.now().minusDays(5))).doesNotContain(userId);
        });
        assertThat(jdbc.queryForObject("select inactive_notice_day from tb_user_profile where user_id = ?", Integer.class, userId)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from tb_user_access_day where user_id = ?", Integer.class, userId)).isOne();
    }

    private String serviceMode(Long userId) {
        return jdbc.queryForObject("select service_mode_code from tb_user_profile where user_id = ?", String.class, userId);
    }

    @Test
    @DisplayName("가입하고 프로필을 저장하지 않으면 회원 기능은 403(MEMBER-403-04)이고, 다시 로그인해 이어서 저장할 수 있다. 두 번은 409")
    void profileIsSavedAfterSignup() throws Exception {
        Map<String, Object> body = signupBody("later@example.com", "01011110995", "ci-later");
        createAccount(body); // 계정은 auth 가 만든다
        Long userId = userIdOf("later@example.com");
        String uuid = uuidOf(userId);
        Map<String, String> member = Map.of("X-User-Role", "ROLE_USER");
        assertThat(jdbc.queryForObject("select concat(date(birth_date), ' ', gender) from tb_user where user_id = ?", String.class, userId)).isEqualTo("1990-01-01 M");
        for (String path : List.of("/v1/members/me", "/v1/recommendations", "/v1/friends", "/v1/chat-rooms", "/v1/members/me/modes")) {
            assertThat(asUser("GET", path, null, userId, uuid, member).code()).as(path).isEqualTo("MEMBER-403-04");
        }
        assertThat(asUser("GET", "/v1/notifications", null, userId, uuid, member).status()).as("프로필이 필요 없는 기능").isEqualTo(200);

        Map<String, Object> tooLong = new HashMap<>(body);
        tooLong.put("nickname", "가".repeat(11));
        assertThat(createProfile(tooLong).status()).isEqualTo(400);
        assertThat(createProfile(body, "사진 아님".getBytes(StandardCharsets.UTF_8)).code()).isEqualTo("MEMBER-400-02");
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
        assertThat(photos.size()).isEqualTo(3);
        assertThat(getImage(photos.path(0).path("url").asString(), userId).statusCode()).as("사진 파일도 저장된다").isEqualTo(200);
        assertThat(createProfile(body).code()).isEqualTo("MEMBER-409-18");
    }

    @Test
    @DisplayName("프로필 만들기를 동시에 여러 번 보내도 하나만 저장되고 나머지는 409(MEMBER-409-18)")
    void createsProfileOnce() throws Exception {
        Map<String, Object> body = signupBody("twice@example.com", "01011110996", "ci-twice");
        createAccount(body); // 계정은 auth 가 만든다

        List<Result> results = new java.util.ArrayList<>();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            for (var future : pool.invokeAll(java.util.Collections.nCopies(4, (java.util.concurrent.Callable<Result>) () -> createProfile(body)))) {
                results.add(future.get());
            }
        }

        assertThat(results).filteredOn(r -> r.status() == 200).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() != 200).extracting(Result::code).containsOnly("MEMBER-409-18");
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
        assertThat(cleared.code()).isEqualTo("MEMBER-400-16");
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
                () -> asUser("PATCH", ideal, Map.of("basic", Map.of("minAge", 30, "maxAge", 30, "minHeight", 160, "maxHeight", 180, "cities", List.of("제주"))), userId, uuid, asMember),
                () -> asUser("PATCH", ideal, Map.of("lifestyle", Map.of("smoker", "N", "drinker", "N", "religions", List.of("NONE"))), userId, uuid, asMember)))).containsExactly(200, 200);
        JsonNode saved = asUser("GET", ideal, null, userId, uuid, asMember).body().path("data");
        assertThat(saved.path("minAge").asInt()).isEqualTo(30);
        assertThat(saved.path("cities").toString()).contains("제주");
        assertThat(saved.path("smoker").asString()).isEqualTo("N");
    }

    @Autowired
    com.nova.anonymousplanet.client.account.AccountInternalClient accountInternalClient;

    @Autowired
    EncryptionProvider encryptionProvider;

    @Test
    @DisplayName("관리자 회원 관리: 조건·연락처로 찾고, 정지하면 바로 로그아웃·로그인 차단, 해제하면 다시 로그인된다")
    void adminMembers() throws Exception {
        signupAndActivate("target_1@example.com", "01011110091", "ci-target-1");
        Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
        String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
        jdbc.update("update tb_user_profile set nickname = '찾는_회원', dating_enabled_yn = 'Y' where user_id = ?", userId);

        String keyword = java.net.URLEncoder.encode("는_회", java.nio.charset.StandardCharsets.UTF_8); // _ 는 아무 글자가 아니라 글자 그대로
        String today = java.time.LocalDate.now().toString();
        assertThat(memberUuids("?nickname=" + keyword + "&status=NORMAL&gender=M&serviceMode=MATCH")).containsExactly(uuid);
        assertThat(memberUuids("?nickname=" + keyword + "&status=SUSPENDED")).isEmpty();
        assertThat(memberUuids("?nickname=" + keyword + "&joinedTo=2000-01-01")).isEmpty();
        assertThat(memberUuids("?nickname=" + keyword + "&joinedFrom=2000-01-01&joinedTo=" + today)).containsExactly(uuid);
        assertThat(memberUuids("?nickname=" + java.net.URLEncoder.encode("는%원", java.nio.charset.StandardCharsets.UTF_8))).as("% 도 글자 그대로").isEmpty();
        assertThat(memberUuids("?size=1")).as("최근 가입 순").containsExactly(uuid);

        String realName = realName(uuid);
        String named = "?name=" + java.net.URLEncoder.encode(realName, java.nio.charset.StandardCharsets.UTF_8);
        assertThat(memberUuids(named)).as("이름은 전체가 같아야 한다").contains(uuid);
        assertThat(memberUuids("?name=" + java.net.URLEncoder.encode(realName.substring(1), java.nio.charset.StandardCharsets.UTF_8))).isEmpty();
        Result internal = post("/internal/v1/members/search-nickname", Map.of(), Map.of());
        assertThat(internal.status()).as("본문이 틀리면 실패").isNotEqualTo(200);

        for (String contact : List.of("target_1@example.com", "010-1111-0091")) {
            Result found = asManager("POST", "/v1/admin/members/search", Map.of("contact", contact));
            assertThat(found.body().path("data").size()).as(contact).isEqualTo(1);
            assertThat(found.body().path("data").get(0).path("userUuid").asString()).isEqualTo(uuid);
        }

        String path = "/v1/admin/members/" + uuid;
        assertThat(asManager("POST", path + "/suspend", Map.of("reason", "욕설 신고")).status()).as("매니저는 정지 불가").isEqualTo(403);
        assertThat(asAdmin("POST", path + "/suspend", Map.of("reason", "욕설 신고")).status()).isEqualTo(200);

        assertThat(asManager("GET", path, null).status()).as("맞선 회원 상세는 관리자 이상").isEqualTo(403);
        Result detail = asAdmin("GET", path, null);
        assertThat(detail.status()).as("상세 응답: %s", detail.body()).isEqualTo(200);
        JsonNode data = detail.body().path("data");
        assertThat(data.path("summary").path("name").asString()).isEqualTo("홍*동");
        assertThat(data.path("summary").path("status").asString()).isEqualTo("SUSPENDED");
        assertThat(data.path("suspendedReason").asString()).isEqualTo("욕설 신고");
        assertThat(data.path("info").path("account").path("email").asString()).isEqualTo("ta****@example.com");
        assertThat(data.path("info").path("hobbies").size()).isEqualTo(2);

        assertThat(asAdmin("POST", path + "/resume", null).status()).isEqualTo(200);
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
        for (int i = 0; i < uuids.size(); i++) {
            updateAccount("update tb_user_privacy set city_hash = ? where user_id = (select user_id from tb_user where user_uuid = ?)",
                    encryptionProvider.hashForSearch(cities[i]), uuids.get(i));
        }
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
    com.nova.anonymousplanet.member.service.ReportEvidenceCleaner reportEvidenceCleaner;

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
        String fileUrl = reportFiles.get(1).path("url").asString().substring("/api/member".length());
        assertThat(asUser("GET", fileUrl, null, reporterId, reporterUuid, asMember).status()).as("회원은 파일도 볼 수 없다").isEqualTo(403);
        assertThat(getReportFile(fileUrl).body()).isEqualTo("sound".getBytes(StandardCharsets.UTF_8));
        assertThat(getReportFile(path + "/files/999999").statusCode()).isEqualTo(404);
        Result handled = asManager("POST", path + "/handle", Map.of("accepted", true, "memo", "확인함", "violationCode", "ABUSE"));
        assertThat(handled.status()).as("처리 응답: %s", handled.body()).isEqualTo(200);
        assertThat(handled.body().path("data").path("summary").path("status").asString()).isEqualTo("REVIEWED");
        assertThat(asManager("POST", path + "/handle", Map.of("accepted", false, "memo", "다시")).code()).isEqualTo("MEMBER-409-03");
        assertThat(asManager("POST", path + "/confirm", Map.of("approved", true, "memo", "확정")).status()).as("매니저는 확정 불가").isEqualTo(403);
        Result confirmed = asAdmin("POST", path + "/confirm", Map.of("approved", true, "memo", "확정"));
        assertThat(confirmed.status()).as("확정 응답: %s", confirmed.body()).isEqualTo(200);
        assertThat(confirmed.body().path("data").path("summary").path("status").asString()).isEqualTo("ACCEPTED");
        assertThat(confirmed.body().path("data").path("sanction").path("type").asString()).isEqualTo("WARNING");
        assertThat(confirmed.body().path("data").path("currentPoints").asInt()).isEqualTo(1);

        assertThat(report(targetUuid, reporterId, reporterUuid).status()).as("처리 뒤 다시 신고").isEqualTo(200);
        assertThat(jdbc.queryForObject("select report_count from tb_user where user_uuid = ?", Integer.class, targetUuid)).isEqualTo(2);

        // 위협(3점)이 확정되면 합계 4점으로 15일 정지, 취소하면 바로 풀린다
        JsonNode sanction = confirmThreat(targetUuid);
        assertThat(sanction.path("type").asString()).isEqualTo("SUSPENSION");
        assertThat(sanction.path("totalPoints").asInt()).isEqualTo(4);
        String cancelPath = "/v1/admin/sanctions/" + sanction.path("sanctionId").asLong() + "/cancel";
        Result cancelled = asAdmin("POST", cancelPath, Map.of("reason", "잘못 판단함"));
        assertThat(cancelled.status()).as("취소 응답: %s", cancelled.body()).isEqualTo(200);
        assertThat(asAdmin("POST", cancelPath, Map.of("reason", "다시")).code()).isEqualTo("MEMBER-409-05");

        // 기간이 끝나면 로그인할 때 풀린다
        assertThat(report(targetUuid, reporterId, reporterUuid).status()).isEqualTo(200);
        assertThat(confirmThreat(targetUuid).path("totalPoints").asInt()).as("취소한 점수는 세지 않는다").isEqualTo(4);

        Long targetId = jdbc.queryForObject("select user_id from tb_user where user_uuid = ?", Long.class, targetUuid);
        Result mine = asUser("GET", "/v1/members/me/sanctions", null, targetId, targetUuid, asMember);
        assertThat(mine.body().path("data").path("sanctions").size()).as("취소한 것은 뺀다: %s", mine.body()).isEqualTo(2);
        assertThat(asManager("GET", "/v1/admin/sanctions?userUuid=" + targetUuid, null).body().path("data").path("totalElements").asInt()).isEqualTo(3);

        String nickname = jdbc.queryForObject("select nickname from tb_user_profile where user_uuid = ?", String.class, targetUuid);
        String keyword = "nickname=" + java.net.URLEncoder.encode(nickname, java.nio.charset.StandardCharsets.UTF_8);
        String realName = realName(targetUuid);
        String name = "name=" + java.net.URLEncoder.encode(realName, java.nio.charset.StandardCharsets.UTF_8);
        for (String adminList : List.of("/v1/admin/sanctions", "/v1/admin/reports")) {
            for (String condition : List.of(keyword, name, keyword + "&" + name)) {
                assertThat(asManager("GET", adminList + "?" + condition, null).body().path("data").path("totalElements").asInt()).as(adminList + " " + condition).isPositive();
            }
            assertThat(asManager("GET", adminList + "?name=nobody", null).body().path("data").path("totalElements").asInt()).isZero();
            assertThat(asManager("GET", adminList + "?nickname=%25%25%25", null).body().path("data").path("totalElements").asInt()).isZero();
        }
    }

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

    /** 화면에 보이는 항목을 모두 고른 이상형. 나이는 맞선 범위 전체라 소개 대상을 거의 줄이지 않는다. overrides 로 일부만 바꾼다 */
    private static Map<String, Object> fullPreference(Map<String, Object> overrides) {
        Map<String, Object> preference = new java.util.HashMap<>(Map.of("minAge", 24, "maxAge", 49, "minHeight", 140, "maxHeight", 200,
                "cities", List.of("제주"), "hobbies", List.of("WINE"), "bodyTypes", List.of("NORMAL"), "mbtis", List.of("INFP"), "bloodTypes", List.of("A+")));
        preference.putAll(Map.of("jobCategories", List.of(com.nova.anonymousplanet.sample.constant.JobCategoryCode.values()[0].getCode()),
                "educationLevels", List.of("HIGH"), "incomeRanges", List.of("PRIVATE"), "religions", List.of("NONE"), "smoker", "N", "drinker", "N",
                "hasChildren", "N", "maritalStatuses", List.of("SINGLE"), "marriagePlans", List.of("UNDECIDED"), "siblingOrders", List.of("FIRST")));
        preference.putAll(overrides);
        return preference;
    }

    /** 가입할 때 받지 않는 소개팅/맞선 필수 항목: 사진 3장(첫 장이 증명사진)과 이상형 */
    private void fillPhotosAndPreference(Long userId) throws Exception {
        String uuid = uuidOf(userId);
        jdbc.update("delete from tb_profile_image where user_id = ?", userId); // 가입할 때 올린 사진
        for (int i = 1; i <= 3; i++) {
            jdbc.update("insert into tb_profile_image (user_id, imageUrl, isMain, id_photo_yn, sortOrder) values (?, ?, ?, ?, ?)",
                    userId, uuid + "/" + UUID.randomUUID() + ".jpg", i == 1 ? "Y" : "N", i == 1 ? "Y" : "N", i);
        }
        assertThat(asUser("PUT", "/v1/members/me/preference", fullPreference(Map.of()), userId, uuid, Map.of("X-User-Role", "ROLE_USER")).status()).isEqualTo(200);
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
        assertThat(asAdmin("POST", matchings, request).code()).as("이미 서로 소개됨").isEqualTo("MEMBER-409-17");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", me, "reason", "나")).code()).isEqualTo("MEMBER-409-17");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", uuidOf(blockedId), "reason", "차단")).code()).isEqualTo("MEMBER-409-17");
        assertThat(asAdmin("POST", matchings, Map.of("userUuid", me, "targetUserUuid", "none", "reason", "없음")).status()).isEqualTo(404);
        updateAccount("update tb_user set status_code = 'SUSPENDED' where user_id = ?", blockedId);
        assertThat(asAdmin("GET", "/v1/admin/members/" + uuidOf(blockedId) + "/matching-candidates", null).code()).as("정지 회원").isEqualTo("MEMBER-409-16");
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
        // 오늘 만 27세가 된 회원은 이 회원뿐이다. 나이만 바꿔서 서비스는 나와 같은 맞선이다
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", today.minusYears(27), youngId);

        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").path("undecidedGroups").size()).as("모두 골랐다").isZero();
        assertThat(asUser("PUT", api, Map.of("minAge", 30, "maxAge", 30), meId, me, asMember).status()).as("빈 항목").isEqualTo(400);
        assertThat(asUser("PUT", api, Map.of("minAge", 30, "maxAge", 20), meId, me, asMember).status()).as("거꾸로 된 나이").isEqualTo(400);
        assertThat(asUser("PUT", api, Map.of("mbtis", List.of("NOPE")), meId, me, asMember).status()).as("없는 코드").isEqualTo(400);
        assertThat(asUser("PUT", api, fullPreference(Map.of("minAge", 28, "maxAge", 28)), meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("28세는 없다").isZero();

        Result saved = asUser("PUT", api, fullPreference(Map.of("minAge", 27, "maxAge", 27, "cities", List.of("서울", "제주"))), meId, me, asMember);
        assertThat(saved.status()).as("변경 응답: %s", saved.body()).isEqualTo(200);
        assertThat(asUser("GET", api, null, meId, me, asMember).body().path("data").toString()).contains("27", "서울", "제주", "INFP");
        JsonNode cards = asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data");
        assertThat(cards.size()).as("소개: %s", cards).isEqualTo(1);
        assertThat(cards.get(0).path("userUuid").asString()).isEqualTo(young);

        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id = ?", youngId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("소개팅 회원은 맞선 회원에게 소개하지 않는다").isZero();

        assertThat(asUser("PUT", api, fullPreference(Map.of()), meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, me, asMember).body().path("data").size()).as("제한을 풀면 다른 회원도").isEqualTo(3);
    }

    @Test
    @DisplayName("모드: 새 회원은 친구찾기만 켜져 있고, 소개팅/맞선을 켠 회원끼리만 소개되며, 관리자 검색과 통계도 켠 회원만 센다")
    void memberModes() throws Exception {
        String count = "select count(*) from tb_user_profile p join tb_user u on u.user_id = p.user_id where p.service_mode_code = 'MATCH' and p.dating_enabled_yn = 'Y' and u.role_code = 'ROLE_USER' and u.status_code <> 'WITHDRAWN'";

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
        assertThat(asUser("PUT", "/v1/members/me/preference", fullPreference(Map.of("minAge", 48, "maxAge", 48)), meId, uuidOf(meId), asMember).status()).isEqualTo(200);

        JsonNode modes = asUser("GET", api, null, friendOnlyId, friendOnly, asMember).body().path("data");
        assertThat(modes.path("friendEnabled").asBoolean()).isTrue();
        assertThat(modes.path("datingEnabled").asBoolean()).isFalse();
        assertThat(asUser("GET", "/v1/recommendations", null, friendOnlyId, friendOnly, asMember).body().path("data").size()).as("켜지 않은 회원은 소개받지 않는다").isZero();
        Result first = asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), asMember);
        assertThat(first.status()).as("소개 응답: %s", first.body()).isEqualTo(200);
        assertThat(first.body().path("data").toString()).as("소개 응답: %s", first.body()).contains(uuidOf(targetId)).doesNotContain(friendOnly);

        assertThat(modes.path("requirements").toString()).isEqualTo("[{\"serviceMode\":\"MATCH\",\"missingItems\":[\"ID_PHOTO\",\"PREFERENCE\"]}]");
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).code()).as("증명사진과 이상형이 없다").isEqualTo("MEMBER-400-14");
        jdbc.update("update tb_user_profile set gender = 'O' where user_id = ?", friendOnlyId);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).code()).as("전에 기타로 가입한 회원은 친구찾기만").isEqualTo("MEMBER-400-13");
        jdbc.update("update tb_user_profile set gender = 'M' where user_id = ?", friendOnlyId);
        fillPhotosAndPreference(friendOnlyId);
        // 소개팅 나이는 신청해서 승인받아야 켠다. 끈 뒤에는 6개월 안이면 바로 다시 켠다
        java.sql.Date original = jdbc.queryForObject("select birthDate from tb_user_profile where user_id = ?", java.sql.Date.class, friendOnlyId);
        jdbc.update("update tb_user_profile set birthDate = ? where user_id = ?", java.time.LocalDate.now().minusYears(22), friendOnlyId);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).code()).isEqualTo("MEMBER-409-27");
        String application = "/v1/members/me/dating-application";
        // 이상형을 모두 고르지 않으면 신청할 수 없다. 나이는 소개팅 범위로 고른다
        Map<String, Object> datePreference = fullPreference(Map.of("minAge", 24, "maxAge", 30));
        assertThat(asUser("PUT", "/v1/members/me/preference", datePreference, friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        jdbc.update("update tb_user_ideal set preference = json_set(preference, '$.hobbies', json_array()) where user_id = ?", friendOnlyId);
        assertThat(asUser("POST", application, null, friendOnlyId, friendOnly, asMember).code()).isEqualTo("MEMBER-400-22");
        assertThat(asUser("PUT", "/v1/members/me/preference", datePreference, friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        assertThat(asUser("POST", application, null, friendOnlyId, friendOnly, asMember).body().path("data").path("status").asString()).isEqualTo("WAITING");
        assertThat(asAdmin("GET", "/v1/admin/dating-applications", null).body().path("data").path("content").get(0).path("userUuid").asString()).isEqualTo(friendOnly);
        String inactive = "/v1/admin/members?inactiveDays=23&dormant=false";
        assertThat(asAdmin("GET", inactive, null).body().path("data").path("totalElements").asInt()).isZero();
        jdbc.update("update tb_user_profile set last_access_at = date_sub(now(), interval 24 day) where user_id = ?", friendOnlyId);
        JsonNode idle = asAdmin("GET", inactive, null).body().path("data").path("content").get(0);
        assertThat(idle.path("userUuid").asString()).isEqualTo(friendOnly);
        assertThat(idle.path("lastAccessAt").asString()).isNotBlank();
        assertThat(asAdmin("GET", "/v1/admin/members?dormant=true", null).body().path("data").path("totalElements").asInt()).isZero();
        jdbc.update("update tb_user_profile set last_access_at = now() where user_id = ?", friendOnlyId);
        JsonNode byAge = asAdmin("GET", "/v1/admin/dating-applications?attempt=FIRST&minAge=22&maxAge=22", null).body().path("data");
        assertThat(byAge.path("content").get(0).path("age").asInt()).isEqualTo(22);
        assertThat(asAdmin("GET", "/v1/admin/dating-applications?attempt=AGAIN", null).body().path("data").path("totalElements").asInt()).isZero();
        assertThat(asAdmin("GET", "/v1/admin/dating-applications?minAge=23", null).body().path("data").path("totalElements").asInt()).isZero();
        assertThat(asSuper("POST", "/v1/admin/members/" + friendOnly + "/dating-application/approve", null).status()).isEqualTo(200);
        assertThat(asUser("GET", api, null, friendOnlyId, friendOnly, asMember).body().path("data").path("datingEnabled").asBoolean()).isTrue();
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", false), friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", false), friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        jdbc.update("update tb_user_profile set birthDate = ?, service_mode_code = 'MATCH', selected_mode = null, match_approved_at = now() where user_id = ?", original, friendOnlyId);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", true), friendOnlyId, friendOnly, asMember).body().path("data").path("serviceMode").asString()).isEqualTo("MATCH");
        assertThat(asUser("PUT", "/v1/members/me/preference", fullPreference(Map.of()), friendOnlyId, friendOnly, asMember).status()).isEqualTo(200);
        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), asMember).body().path("data").toString()).contains(uuidOf(targetId), friendOnly);

        jdbc.update("update tb_user_profile set last_access_at = ? where user_id = ?", java.time.LocalDateTime.now().minusDays(8), friendOnlyId);
        jdbc.update("delete from tb_user_recommendation where user_id = ?", meId);
        assertThat(asUser("GET", "/v1/recommendations", null, meId, uuidOf(meId), asMember).body().path("data").toString()).as("7일 미접속은 빠진다").doesNotContain(friendOnly);
        jdbc.update("update tb_user_profile set last_access_at = ? where user_id = ?", java.time.LocalDateTime.now(), friendOnlyId);
        String search = "/v1/admin/members?size=100&serviceMode=MATCH&minAge=48&maxAge=48";
        assertThat(asAdmin("GET", search, null).body().path("data").toString()).contains(uuidOf(targetId), friendOnly);
        assertThat(asUser("PUT", api + "/FRIEND", Map.of("enabled", false), targetId, uuidOf(targetId), asMember).status()).isEqualTo(200);
        assertThat(asUser("PUT", api + "/DATING", Map.of("enabled", false), targetId, uuidOf(targetId), asMember).code()).as("마지막 모드").isEqualTo("MEMBER-400-15");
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
    @DisplayName("이름 보기: 상세에는 가린 이름, 이유를 적으면 전체 이름. 이유가 없으면 400, 맞선 회원은 매니저 불가")
    void revealName() throws Exception {
        Long userId = signupForMatch("name-me", "01011110772", "F");
        jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id = ?", userId);
        String path = "/v1/admin/members/" + uuidOf(userId);

        jdbc.update("update tb_user_profile set dating_enabled_yn = 'N' where user_id = ?", userId);
        JsonNode summary = asManager("GET", path, null).body().path("data").path("summary");
        assertThat(summary.path("introductionState").isNull()).as("소개팅을 켜지 않음").isTrue();
        jdbc.update("update tb_user_profile set dating_enabled_yn = 'Y' where user_id = ?", userId);
        assertThat(asManager("GET", path, null).body().path("data").path("summary").path("introductionState").asString()).isEqualTo("RECEIVING");
        jdbc.update("update tb_user_profile set height = null where user_id = ?", userId);
        assertThat(asManager("GET", path, null).body().path("data").path("summary").path("introductionState").asString()).isEqualTo("INCOMPLETE");
        String masked = summary.path("name").asString();
        String full = asManager("POST", path + "/name", Map.of("reason", "본인 확인")).body().path("data").path("name").asString();
        assertThat(masked).contains("*");
        assertThat(full).doesNotContain("*").startsWith(masked.substring(0, 1));
        assertThat(asManager("POST", path + "/name", Map.of("reason", " ")).status()).isEqualTo(400);

        jdbc.update("update tb_user_profile set service_mode_code = 'MATCH', dating_enabled_yn = 'Y' where user_id = ?", userId);
        assertThat(asManager("POST", path + "/name", Map.of("reason", "본인 확인")).status()).isEqualTo(403);
    }

    @Test
    @DisplayName("회원 활동 정보: 설문 답은 관리자 이상에게만, 맞선 회원 상세는 매니저가 볼 수 없다")
    void memberActivities() throws Exception {
        Long userId = signupForMatch("act-me", "01011110771", "F");
        String path = "/v1/admin/members/" + uuidOf(userId);
        jdbc.update("update tb_user_profile set service_mode_code = 'DATE' where user_id = ?", userId);

        JsonNode manager = asManager("GET", path + "/activities", null).body().path("data");
        assertThat(manager.path("signupApplications").isArray()).isTrue();
        assertThat(manager.path("counts").path("friends").asLong()).isZero();
        assertThat(manager.path("surveyAnswers").isArray()).isFalse();
        long question = asAdmin("POST", "/v1/admin/survey-questions", Map.of("category", "MONEY", "question", "질문", "questionEn", "Q",
                "content", "설명 글", "choices", List.of(Map.of("text", "아낀다", "textEn", "a"), Map.of("text", "쓴다", "textEn", "b")))).body().path("data").path("questionId").asLong();
        jdbc.update("insert into tb_survey_answer (user_id, question_id, choice_no, survey_date) values (?, ?, 2, '2026-01-01')", userId, question);
        assertThat(asAdmin("GET", "/v1/admin/survey-questions/" + question, null).body().path("data").path("content").asString()).isEqualTo("설명 글");
        assertThat(asAdmin("GET", "/v1/admin/survey-questions?type=TEXT", null).body().path("data").toString()).doesNotContain("설명 글");
        assertThat(asAdmin("GET", "/v1/admin/survey-questions?type=CHOICE&size=100", null).body().path("data").toString()).contains("설명 글");
        JsonNode answers = asAdmin("GET", path + "/activities", null).body().path("data").path("surveyAnswers");
        assertThat(answers.get(0).path("choiceText").asString()).isEqualTo("쓴다");
        jdbc.update("delete from tb_survey_answer where question_id = ?", question);
        jdbc.update("delete from tb_survey_question where question_id = ?", question);

        jdbc.update("update tb_user_profile set service_mode_code = 'MATCH', dating_enabled_yn = 'Y' where user_id = ?", userId);
        assertThat(asManager("GET", path, null).status()).isEqualTo(403);
        assertThat(asManager("GET", path + "/activities", null).status()).isEqualTo(403);
        assertThat(asAdmin("GET", path, null).status()).isEqualTo(200);
    }

    @Test
    @DisplayName("필수 항목: 하나라도 모자라면 소개하지 않고, 소개할 회원을 찾는 조건이 모자란 항목 계산과 항목마다 같다")
    void datingItems() throws Exception {
        Long meId = signupForMatch("item-me", "01011110988", "F");
        Long targetId = signupForMatch("item-target", "01011110989", "M");
        var items = beanFactory.getBean(com.nova.anonymousplanet.member.service.DatingItemService.class);
        var profiles = beanFactory.getBean(com.nova.anonymousplanet.member.repository.UserProfileRepository.class);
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
        assertThat(sqls).as("키는 비울 수 없는 칸이다").hasSize(com.nova.anonymousplanet.member.constant.DatingItemCode.values().length);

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
            boolean required = !item.equals("없음") && !com.nova.anonymousplanet.member.constant.DatingItemCode.valueOf(item).isMatchOnly();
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
        // 기본 정보·접속 표시·답한 비율. 요청 5개 중 4개에 답하면 80
        assertThat(both.path("basicInfo").has("jobCategory")).isTrue();
        assertThat(both.path("answerRate").isNull()).as("요청이 5개보다 적으면 보이지 않는다").isTrue();
        // 마지막 로그인은 계정의 사본이라 확인한 뒤 되돌린다
        Object lastLogin = jdbc.queryForObject("select last_login_at from tb_user_profile where user_id = ?", Object.class, targetId);
        jdbc.update("update tb_user_profile set last_login_at = ?, height = 175 where user_id = ?", java.time.LocalDateTime.now(), targetId);
        for (int i = 1; i <= 5; i++) {
            jdbc.update("insert into tb_friend_request (mode_code, requester_user_id, receiver_user_id, status_code, requested_at, rejected_at) values ('DATING', ?, ?, ?, ?, ?)",
                    -i, targetId, i < 5 ? "REJECTED" : "PENDING", java.time.LocalDateTime.now().minusDays(20), i < 5 ? java.time.LocalDateTime.now() : null);
        }
        JsonNode trusted = asUser("GET", path, null, meId, uuidOf(meId), asMember).body().path("data");
        assertThat(trusted.path("answerRate").asInt()).isEqualTo(80);
        assertThat(trusted.path("summary").path("lastActive").asString()).isEqualTo("TODAY");
        assertThat(trusted.path("basicInfo").path("height").asInt()).isEqualTo(175);
        jdbc.update("delete from tb_friend_request where receiver_user_id = ?", targetId);
        jdbc.update("update tb_user_profile set last_login_at = ? where user_id = ?", lastLogin, targetId);

        // 회사명·학교는 본인이 공개했을 때만 보인다. 특기는 본인이 저장한다
        assertThat(both.path("companyName").isNull()).isTrue();
        Map<String, String> targetMember = Map.of("X-User-Role", "ROLE_USER");
        Result saved = asUser("PATCH", "/v1/members/me/profile", Map.of("hobby", Map.of("hobbies", List.of("TRAVEL"), "specialties", List.of("COOKING", "IT"))),
                targetId, uuidOf(targetId), targetMember);
        assertThat(saved.status()).as("특기 저장: %s", saved.body()).isEqualTo(200);
        jdbc.update("update tb_user_profile set company_name = '노바', kindergarten = '해님유치원', university = '노바대학교', graduate_school = '노바대학원', major = '컴퓨터공학', graduate_major = '인공지능' where user_id = ?", targetId);
        JsonNode hidden = asUser("GET", path, null, meId, uuidOf(meId), asMember).body().path("data");
        assertThat(hidden.path("companyName").isNull()).isTrue();
        assertThat(hidden.path("kindergarten").isNull()).isTrue();
        assertThat(hidden.path("university").isNull()).isTrue();
        assertThat(hidden.path("graduateSchool").isNull()).isTrue();
        assertThat(hidden.path("major").isNull()).isTrue();
        assertThat(hidden.path("graduateMajor").isNull()).isTrue();
        assertThat(hidden.path("specialties").toString()).isEqualTo("[\"COOKING\",\"IT\"]");
        jdbc.update("update tb_user_profile set company_public_yn = 'Y', school_public_yn = 'Y' where user_id = ?", targetId);
        JsonNode shown = asUser("GET", path, null, meId, uuidOf(meId), asMember).body().path("data");
        assertThat(shown.path("companyName").asString()).isEqualTo("노바");
        assertThat(shown.path("kindergarten").asString()).isEqualTo("해님유치원");
        assertThat(shown.path("university").asString()).isEqualTo("노바대학교");
        assertThat(shown.path("graduateSchool").asString()).isEqualTo("노바대학원");
        assertThat(shown.path("major").asString()).isEqualTo("컴퓨터공학");
        assertThat(shown.path("graduateMajor").asString()).isEqualTo("인공지능");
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
        assertThat(asUser("POST", api, Map.of("userUuid", other), meId, me, asMember).code()).as("소개 전").isEqualTo("MEMBER-404-01");
        introduce(meId, otherId);
        assertThat(asUser("GET", "/v1/recommendations/" + other, null, meId, me, asMember).body().path("data").path("canRequest").asBoolean()).as("소개받음").isTrue();

        List<Integer> statuses = together(List.of(
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", api, Map.of("userUuid", other), meId, me, asMember)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409);
        assertThat(asUser("GET", "/v1/recommendations/" + other, null, meId, me, asMember).body().path("data").path("canRequest").asBoolean()).as("이미 보냄").isFalse();

        JsonNode received = asUser("GET", api + "?direction=RECEIVED", null, otherId, other, asMember).body().path("data");
        assertThat(received.size()).as("받은 목록: %s", received).isEqualTo(1);
        assertThat(received.get(0).path("member").path("userUuid").asString()).isEqualTo(me);
        assertThat(received.toString()).as("실명·구/군은 없다").doesNotContain("홍길동", "서귀포시");
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, otherId, other, asMember).status()).as("요청을 받으면 프로필을 볼 수 있다").isEqualTo(200);
        String path = api + "/" + received.get(0).path("requestId").asLong();
        assertThat(asUser("POST", path + "/accept", null, strangerId, uuidOf(strangerId), asMember).code()).as("남의 요청").isEqualTo("MEMBER-404-06");
        assertThat(asUser("POST", path + "/accept", null, meId, me, asMember).code()).as("보낸 사람").isEqualTo("MEMBER-404-06");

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
        assertThat(asUser("POST", api, Map.of("userUuid", other), meId, me, asMember).code()).isEqualTo("MEMBER-409-06");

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
        var profiles = beanFactory.getBean(com.nova.anonymousplanet.member.repository.UserProfileRepository.class);

        java.util.function.Supplier<List<?>> candidates = () -> new org.springframework.transaction.support.TransactionTemplate(transactionManager)
                .execute(tx -> recommendationService.findManualCandidates(profiles.findById(otherId).orElseThrow(), meId));

        // 모임이 없어 친구찾기 요청은 아직 보낼 수 없다. 친구찾기 친구는 DB 에 직접 만든다
        introduce(meId, otherId);
        assertThat(asUser("POST", requests, Map.of("userUuid", other, "mode", "FRIEND"), meId, me, asMember).code()).isEqualTo("MEMBER-404-01");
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
        assertThat(asUser("GET", "/v1/recommendations/" + me, null, otherId, other, asMember).code()).isEqualTo("MEMBER-404-01");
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
        assertThat(asUser("POST", "/v1/chat-rooms/" + dating.get(0).path("roomId").asLong() + "/messages", Map.of("content", "글"), meId, me, asMember).code()).isEqualTo("MEMBER-409-10");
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

        assertThat(asUser("GET", messages, null, strangerId, uuidOf(strangerId), asMember).code()).as("남의 채팅방").isEqualTo("MEMBER-404-07");
        assertThat(asUser("GET", api, null, meId, me, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING")).status()).as("승인 대기 회원").isEqualTo(403);

        // 친구를 삭제하면 볼 수만 있다
        assertThat(asUser("DELETE", "/v1/friends/" + other, null, meId, me, asMember).status()).isEqualTo(200);
        assertThat(asUser("POST", messages, Map.of("content", "글"), otherId, other, asMember).code()).isEqualTo("MEMBER-409-10");
        JsonNode ended = asUser("GET", messages, null, otherId, other, asMember).body().path("data");
        assertThat(ended.path("messages").size()).isEqualTo(5);
        assertThat(ended.path("sendable").asBoolean()).isFalse();

        // 다시 요청하는 것도 동시에 눌러 한 번뿐이고, 다시 친구가 되면 예전 채팅방과 대화를 이어서 쓴다. 소개 기록이 없어도 된다
        jdbc.update("delete from tb_user_recommendation where user_id in (?, ?)", meId, otherId);
        String requests = "/v1/friend-requests";
        assertThat(together(List.of(
                () -> asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember),
                () -> asUser("POST", requests, Map.of("userUuid", other), meId, me, asMember)))).containsExactlyInAnyOrder(200, 409);
        assertThat(asUser("POST", messages, Map.of("content", "글"), meId, me, asMember).code()).as("수락 전").isEqualTo("MEMBER-409-10");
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
        assertThat(asUser("GET", messages, null, meId, me, asMember).code()).isEqualTo("MEMBER-404-07");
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
        for (Long id : List.of(meId, otherId, strangerId)) {
            redis.opsForHash().put("refresh:" + uuidOf(id), "socket-phone", "session"); // auth 가 로그인할 때 만드는 세션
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
        var handler = beanFactory.getBean(com.nova.anonymousplanet.member.socket.ChatSocketHandler.class);
        redis.delete("refresh:" + me);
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
        assertThat(asSuper("POST", "/v1/admin/members/" + me + "/reject", Map.of("reason", "사진")).status()).isEqualTo(200);
        assertThat(asUser("GET", "/v1/notifications", null, meId, me, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING")).body()
                .path("data").path("notifications").get(0).path("type").asString()).isEqualTo("SIGNUP_REJECTED");
        assertThat(asSuper("POST", "/v1/admin/members/" + me + "/approve", null).status()).isEqualTo(200);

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
        assertThat(inquire(meId, me, "제목 6", "NORMAL").code()).isEqualTo("MEMBER-429-01");
        assertThat(todos().path("unansweredInquiries").asLong() - before).isEqualTo(5);

        JsonNode mine = asUser("GET", "/v1/inquiries?size=2", null, meId, me, asMember).body().path("data");
        assertThat(mine.path("totalElements").asLong()).isEqualTo(5);
        assertThat(mine.path("content").get(0).path("title").asString()).as("최근 순").isEqualTo("제목 5");
        JsonNode detail = asUser("GET", "/v1/inquiries/" + id, null, meId, me, asMember).body().path("data");
        assertThat(detail.path("summary").path("title").asString()).isEqualTo("제목 & 1");
        assertThat(detail.path("content").asString()).as("원래 글자 그대로").isEqualTo("내용 <b>\n둘째 줄");
        assertThat(detail.path("answer").isNull()).isTrue();
        String fileUrl = detail.path("files").get(0).path("url").asString().replace("/api/member", "");
        assertThat(inquiryFileStatus(fileUrl, meId, me, "ROLE_USER")).isEqualTo(200);
        assertThat(inquiryFileStatus(fileUrl, otherId, uuidOf(otherId), "ROLE_USER")).as("다른 회원의 파일").isEqualTo(404);
        assertThat(asUser("GET", "/v1/inquiries/" + id, null, otherId, uuidOf(otherId), asMember).code()).isEqualTo("MEMBER-404-09");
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
        assertThat(inquiryFileStatus(adminDetail.path("inquiry").path("files").get(0).path("url").asString().replace("/api/member", ""), 9_001L, "test-manager", "ROLE_MANAGER")).isEqualTo(200);

        Result answered = asManager("POST", path + "/answer", Map.of("answer", "답변 <확인>"));
        assertThat(answered.status()).as("답변 응답: %s", answered.body()).isEqualTo(200);
        assertThat(asManager("POST", path + "/answer", Map.of("answer", "또")).code()).isEqualTo("MEMBER-409-11");
        assertThat(inquiryIds(list)).as("답변한 것은 뒤로 간다").containsSubsequence(id + 1, id);
        assertThat(asUser("GET", "/v1/inquiries/" + id, null, meId, me, asMember).body().path("data").path("answer").asString()).isEqualTo("답변 <확인>");
        JsonNode notice = asUser("GET", "/v1/notifications", null, meId, me, asMember).body().path("data").path("notifications").get(0);
        assertThat(notice.path("type").asString()).isEqualTo("INQUIRY_ANSWERED");
        assertThat(notice.path("referenceId").asLong()).isEqualTo(id);
        assertThat(todos().path("unansweredInquiries").asLong() - before).isEqualTo(4);

        // 탈퇴하고 보관 기간이 지나면 문의와 첨부 파일도 지워진다
        String key = jdbc.queryForObject("select storage_key from tb_inquiry_file where inquiry_id = ?", String.class, id);
        assertThat(fileStorage.load(key)).isPresent();
        withdraw(meId); // 탈퇴 처리는 auth 가 한다
        updateAccount("update tb_user set withdrawn_at = ? where user_id = ?", java.time.LocalDateTime.now().minusMonths(7), meId);
        withdrawnMemberCleaner.purgeExpired();
        assertThat(count("select count(*) from tb_inquiry where user_id = ?", meId)).isZero();
        assertThat(count("select count(*) from tb_inquiry_file where inquiry_id between ? and ?", id, id + 4)).isZero();
        assertThat(fileStorage.load(key)).isEmpty();
        assertThat(todos().path("unansweredInquiries").asLong()).isEqualTo(before);
    }

    @Autowired
    com.nova.anonymousplanet.member.service.GuestInquiryCleaner guestInquiryCleaner;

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
        assertThat(post("/v1/guest-inquiries", body, ip).code()).isEqualTo("MEMBER-429-01");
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
        assertThat(post("/v1/guest-inquiries/lookup", Map.of("inquiryNo", "2222-2222-2222", "password", "pass12"), Map.of()).code()).isEqualTo("MEMBER-404-11");
        for (int i = 0; i < 5; i++) {
            assertThat(post("/v1/guest-inquiries/lookup", Map.of("inquiryNo", no, "password", "wrong1"), Map.of()).code()).isEqualTo("MEMBER-404-11");
        }
        assertThat(post("/v1/guest-inquiries/lookup", right, Map.of()).code()).isEqualTo("MEMBER-429-02");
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
        assertThat(asManager("GET", url + "/999999", null).code()).isEqualTo("MEMBER-404-12");
        jdbc.update("delete from tb_survey_question");
    }

    @Test
    @DisplayName("주관식 설문: 글로 답하고 점수에 쓰지 않으며, 관리자 이상만 5명부터 이름 없이 읽는다")
    void surveyText() throws Exception {
        String url = "/v1/admin/survey-questions";
        jdbc.update("delete from tb_survey_answer");
        jdbc.update("delete from tb_survey_question");
        Map<String, Object> body = new HashMap<>(Map.of("category", "MONEY", "question", "돈은?", "questionEn", "Money?", "type", "TEXT"));
        Map<String, Object> wrong = new HashMap<>(body);
        wrong.put("choices", List.of(Map.of("text", "a", "textEn", "a"), Map.of("text", "b", "textEn", "b")));
        assertThat(asAdmin("POST", url, wrong).status()).as("주관식에는 보기를 넣지 않는다").isEqualTo(400);
        wrong.put("type", "CHOICE");
        wrong.put("choices", List.of());
        assertThat(asAdmin("POST", url, wrong).status()).as("객관식은 보기가 2개 이상").isEqualTo(400);
        JsonNode created = asAdmin("POST", url, body).body().path("data");
        assertThat(created.path("type").asString()).isEqualTo("TEXT");
        long id = created.path("questionId").asLong();
        assertThat(asAdmin("PUT", url + "/" + id + "/visibility", Map.of("visible", true)).status()).isEqualTo(200);

        Long meId = signupForMatch("survey-text", "01011117270", "F");
        String me = uuidOf(meId);
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        assertThat(asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data").path("questions").get(0).path("type").asString())
                .isEqualTo("TEXT");
        for (Map<String, Object> invalid : List.of(Map.<String, Object>of("questionId", id), Map.<String, Object>of("questionId", id, "text", "  "),
                Map.<String, Object>of("questionId", id, "text", "가".repeat(201)))) {
            assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", List.of(invalid)), meId, me, asMember).status()).isEqualTo(400);
        }
        assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", List.of(Map.of("questionId", id, "choiceNo", 1))), meId, me, asMember).code())
                .isEqualTo("MEMBER-409-19");
        assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", List.of(Map.of("questionId", id, "text", "저축 & 여행"))), meId, me, asMember)
                .status()).isEqualTo(200);
        JsonNode mine = asUser("GET", "/v1/surveys/answers", null, meId, me, asMember).body().path("data").path("content").get(0);
        assertThat(mine.path("text").asString()).isEqualTo("저축 & 여행");
        assertThat(mine.path("choiceNo").isNull()).isTrue();

        String texts = "/v1/admin/statistics/surveys/" + id + "/texts";
        assertThat(asAdmin("GET", texts, null).body().path("data").path("content").size()).as("5명보다 적으면 가린다").isZero();
        for (int i = 1; i <= 4; i++) {
            jdbc.update("insert into tb_survey_answer (user_id, question_id, answer_text, survey_date) values (?, ?, ?, '2026-01-01')", -i, id, "답 " + i);
        }
        JsonNode read = asAdmin("GET", texts, null).body().path("data");
        assertThat(read.path("totalElements").asInt()).isEqualTo(5);
        assertThat(read.path("content").get(0).size()).as("답 말고는 주지 않는다").isEqualTo(1);
        assertThat(asManager("GET", texts, null).status()).isEqualTo(403);
        assertThat(asAnalyst(texts).status()).isEqualTo(403);
        JsonNode statistics = asAnalyst("/v1/admin/statistics/surveys").body().path("data").path("content").get(0);
        assertThat(statistics.path("type").asString()).isEqualTo("TEXT");
        assertThat(statistics.path("answers").asLong()).isEqualTo(5);
        assertThat(statistics.path("choices").size()).isZero();
        jdbc.update("delete from tb_survey_answer");
        jdbc.update("delete from tb_survey_question");
    }

    @Test
    @DisplayName("알림 설정과 새 알림: 새 채팅은 방마다 하나, 끈 종류는 쌓이지 않고, 하루 알림은 하루 한 번")
    void notificationSettingsAndNewTypes() throws Exception {
        Long meId = signupForMatch("noti-me", "01011117271", "F");
        Long otherId = signupForMatch("noti-other", "01011117272", "M");
        Map<String, String> asMember = Map.of("X-User-Role", "ROLE_USER");
        String me = uuidOf(meId);
        JsonNode settings = asUser("GET", "/v1/notifications/settings", null, meId, me, asMember).body().path("data");
        assertThat(settings.path("introduction").asBoolean()).isTrue();

        jdbc.update("delete from tb_user_notification where user_id = ?", meId);
        for (int i = 0; i < 2; i++) {
            notificationService.notify(meId, NotificationTypeCode.NEW_CHAT, MemberModeCode.DATING, otherId, 7L);
        }
        assertThat(count("select count(*) from tb_user_notification where user_id = ?", meId)).isEqualTo(1);
        JsonNode chat = asUser("GET", "/v1/notifications", null, meId, me, asMember).body().path("data").path("notifications").get(0);
        assertThat(chat.path("member").isNull()).as("상대를 담지 않는다").isTrue();
        notificationService.readChat(meId, 7L);
        notificationService.notify(meId, NotificationTypeCode.NEW_CHAT, MemberModeCode.DATING, otherId, 7L);
        assertThat(count("select count(*) from tb_user_notification where user_id = ?", meId)).isEqualTo(2);

        jdbc.update("delete from tb_user_notification where user_id = ?", meId);
        jdbc.update("delete from tb_survey_answer");
        jdbc.update("delete from tb_survey_question");
        String url = "/v1/admin/survey-questions";
        long question = asAdmin("POST", url, Map.of("category", "MONEY", "question", "알림?", "questionEn", "Q", "type", "TEXT"))
                .body().path("data").path("questionId").asLong();
        asAdmin("PUT", url + "/" + question + "/visibility", Map.of("visible", true));
        String today = "notification:daily:TODAY_%s:" + java.time.LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        redis.delete(List.of(today.formatted("SURVEY"), today.formatted("RECOMMENDATION")));
        dailyNotificationSender.sendSurveys();
        dailyNotificationSender.sendSurveys();
        dailyNotificationSender.sendRecommendations();
        assertThat(jdbc.queryForList("select type_code from tb_user_notification where user_id = ? order by type_code", String.class, meId))
                .containsExactly("TODAY_RECOMMENDATION", "TODAY_SURVEY");

        Map<String, Object> off = Map.of("meeting", true, "friendChat", false, "introduction", false, "notice", true);
        assertThat(asUser("PUT", "/v1/notifications/settings", Map.of("meeting", true), meId, me, asMember).status()).isEqualTo(400);
        assertThat(asUser("PUT", "/v1/notifications/settings", off, meId, me, asMember).body().path("data").path("friendChat").asBoolean()).isFalse();
        jdbc.update("delete from tb_user_notification where user_id = ?", meId);
        notificationService.notify(meId, NotificationTypeCode.NEW_CHAT, MemberModeCode.DATING, otherId, 7L);
        notificationService.notify(meId, NotificationTypeCode.TODAY_SURVEY, MemberModeCode.DATING, null, null);
        notificationService.notify(meId, NotificationTypeCode.SANCTIONED, null, null, 1L);
        assertThat(jdbc.queryForList("select type_code from tb_user_notification where user_id = ?", String.class, meId)).containsExactly("SANCTIONED");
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
        assertThat(asUser("POST", "/v1/surveys/today", Map.of("answers", answers.subList(0, 2)), meId, me, asMember).code()).isEqualTo("MEMBER-409-19");
        List<Integer> statuses = together(java.util.Collections.nCopies(3,
                () -> asUser("POST", "/v1/surveys/today", Map.of("answers", answers), meId, me, asMember)));
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409);
        assertThat(count("select count(*) from tb_survey_answer where user_id = ?", meId)).isEqualTo(3);
        JsonNode submitted = asUser("GET", "/v1/surveys/today", null, meId, me, asMember).body().path("data");
        assertThat(submitted.path("submitted").asBoolean()).isTrue();
        assertThat(submitted.path("questions").size()).isZero();

        question.put("question", "바꾼 질문");
        assertThat(asAdmin("PUT", url + "/" + ids.getFirst(), question).code()).isEqualTo("MEMBER-409-15");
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
        assertThat(asAdmin("PUT", weights, Map.of("hobby", 10, "age", 0, "region", 80, "lifestyle", 0)).code()).isEqualTo("MEMBER-400-12");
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
        assertThat(asUser("PUT", "/v1/members/me/preference", fullPreference(Map.of()), meId, me, asMember).status()).isEqualTo(200);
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
        withdraw(meId); // 탈퇴 처리는 auth 가 한다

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

        assertThat(asManager("POST", memos, Map.of("content", "지운 뒤 메모")).code()).isEqualTo("MEMBER-409-13");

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
        assertThat(asSuper("DELETE", "/v1/admin/members/" + uuidOf(otherId) + "/memos/" + memoId, null).code()).as("다른 회원의 주소").isEqualTo("MEMBER-404-10");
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
        assertThat(asManager("POST", memos, Map.of("content", "넷")).code()).isEqualTo("MEMBER-409-12");
        assertThat(asManager("GET", memos + "?size=100", null).body().path("data").path("content").size()).isEqualTo(100);
        assertThat(asManager("GET", "/v1/admin/members/no-such-member/memos", null).code()).isEqualTo("MEMBER-404-01");
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Autowired
    com.nova.anonymousplanet.member.service.WithdrawnMemberCleaner withdrawnMemberCleaner;

    @Autowired
    com.nova.anonymousplanet.member.storage.FileStorage fileStorage;

    @Autowired
    com.nova.anonymousplanet.member.service.NotificationService notificationService;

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

        assertThat(sendImage(room, "아님".getBytes(StandardCharsets.UTF_8), otherId, other).code()).isEqualTo("MEMBER-400-02");
        assertThat(sendImage(room, TestImages.png(20, 10), strangerId, uuidOf(strangerId)).code()).isEqualTo("MEMBER-404-07");
        Result sent = sendImage(room, TestImages.png(20, 10), otherId, other);
        assertThat(sent.status()).as("사진 보내기: %s", sent.body()).isEqualTo(200);
        String imageUrl = sent.body().path("data").path("imageUrl").asString();
        assertThat(sent.body().path("data").path("content").isNull()).isTrue();
        String imagePath = imageUrl.replace("/api/member", "");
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
        assertThat(imageStatus(evidence.get(49).path("imageUrl").asString().replace("/api/member", ""), 999L, "manager-uuid", "ROLE_MANAGER")).isEqualTo(200);
        assertThat(asUser("GET", admin + "/messages", null, meId, me, asMember).status()).as("회원은 볼 수 없다").isEqualTo(403);

        // 대화한 적이 없는 신고
        assertThat(report(other, strangerId, uuidOf(strangerId)).status()).isEqualTo(200);
        long emptyId = jdbc.queryForObject("select max(report_id) from tb_user_report", Long.class);
        assertThat(asManager("GET", "/v1/admin/reports/" + emptyId + "/messages", null).body().path("data").size()).isZero();
        assertThat(asManager("GET", "/v1/admin/reports/999999/messages", null).code()).isEqualTo("MEMBER-404-03");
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

    private String realName(String userUuid) {
        return encryptionProvider.decrypt(jdbc.queryForObject("select v.name from tb_user_privacy v join tb_user u on u.user_id = v.user_id where u.user_uuid = ?", String.class, userUuid));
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

        assertThat(asAnalyst("/v1/admin/statistics/members").status()).isEqualTo(200);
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

        jdbc.update("update tb_user_recommendation set service_mode_code = 'MATCH' where user_id = 990000");
        assertThat(statistics("/matching?days=7&service=MATCH").path("recommendations").path("total").asLong()).isGreaterThanOrEqualTo(7);
        assertThat(statistics("/matching/daily?days=7&service=DATE").size()).isEqualTo(7);
        assertThat(statistics("/matching/weights?days=7&service=MATCH").isArray()).isTrue();
        JsonNode types = statistics("/member-types");
        assertThat(types.size()).isEqualTo(3);
        assertThat(types.get(0).path("total").asLong()).isEqualTo(
                types.get(0).path("normal").asLong() + types.get(0).path("suspended").asLong()
                        + types.get(0).path("dormant").asLong() + types.get(0).path("dormantSoon").asLong());
        assertThat(statistics("/approvals").size()).isEqualTo(3);
        assertThat(statistics("/reviews?days=30").size()).isEqualTo(3);
        assertThat(statistics("/friend").path("genders").size()).isEqualTo(3);
        jdbc.update("delete from tb_friend_request where requester_user_id = 990000");
        jdbc.update("delete from tb_user_recommendation where user_id = 990000");
    }

    @Test
    @DisplayName("가입 승인제: 대기 회원은 로그인만 되고 소개·친구·신고가 막히며, 반려 → 다시 신청 → 승인을 거쳐 정상이 된다")
    void signupApproval() throws Exception {
        // 이 테스트의 매니저가 담당자가 되게 한다
        var reviewers = ((JdbcAccountClient) accountInternalClient).reviewers;
        reviewers.add(new com.nova.anonymousplanet.client.account.AccountInternalDto.Reviewer(9_005L, "test-manager", "매니저",
                com.nova.anonymousplanet.core.constant.UserRoleCode.MANAGER));
        Map<String, String> managerRole = Map.of("X-User-Role", "ROLE_MANAGER");
        approvalRequired = true;
        try {
            Result signup = signup("wait@example.com", "01011110501", "ci-wait");
            assertThat(signup.status()).as("가입 응답: %s", signup.body()).isEqualTo(200);
            Long userId = jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class);
            String uuid = jdbc.queryForObject("select user_uuid from tb_user where user_id = ?", String.class, userId);
            assertThat(statusOf(userId)).isEqualTo("PENDING");
            assertThat(serviceMode(userId)).isEqualTo("NONE");
            Map<String, String> waiting = Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "PENDING");
            for (String path : List.of("/v1/recommendations", "/v1/recommendations/" + uuid, "/v1/friend-requests?direction=RECEIVED", "/v1/friends", "/v1/blocks")) {
                assertThat(asUser("GET", path, null, userId, uuid, waiting).code()).as(path).isEqualTo("MEMBER-403-02");
            }
            for (String path : List.of("/v1/friend-requests", "/v1/blocks")) {
                assertThat(asUser("POST", path, Map.of(), userId, uuid, waiting).code()).as(path).isEqualTo("MEMBER-403-02");
            }
            assertThat(report("someone", userId, uuid, "PENDING").code()).as("신고").isEqualTo("MEMBER-403-02");
            assertThat(asUser("GET", "/v1/members/me", null, userId, uuid, waiting).status()).as("프로필은 볼 수 있음").isEqualTo(200);

            assertThat(membersBy("WAITING")).contains(uuid);
            assertThat(membersBy("REJECTED")).doesNotContain(uuid);
            assertThat(membersBy("APPROVED")).isNotEmpty().doesNotContain(uuid);
            String member = "/v1/admin/members/" + uuid;
            assertThat(asAdmin("POST", member + "/suspend", Map.of("reason", "사유")).code()).isEqualTo("MEMBER-409-09");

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

            // 심사 열기 → 매니저가 영구 반려를 올림 → 관리자 결정 → 이의
            assertThat(asUser("POST", member + "/application/open", null, 9_005L, "test-manager", managerRole).body().path("data").path("editable").asBoolean()).isTrue();
            assertThat(asAdmin("POST", member + "/application/open", null).body().path("data").path("editable").asBoolean()).as("남이 연 심사").isFalse();
            JsonNode opened = asUser("GET", "/v1/admin/signup-applications?assignee=ME", null, 9_005L, "test-manager", managerRole).body().path("data");
            assertThat(opened.path("content").get(0).path("inReview").asBoolean()).isTrue();
            assertThat(asUser("GET", "/v1/admin/signup-applications?assignee=NONE", null, 9_005L, "test-manager", managerRole).body().path("data").path("totalElements").asLong()).isZero();
            assertThat(asUser("GET", "/v1/admin/signup-applications?assignee=OTHER", null, 9_005L, "test-manager", managerRole).body().path("data").path("totalElements").asLong()).isZero();
            assertThat(asUser("POST", member + "/reject", Map.of("reason", "도용", "type", "PERMANENT", "opinion", "확인 요청", "category", "STOLEN_PHOTO"), 9_005L, "test-manager", managerRole).status()).isEqualTo(200);
            assertThat(jdbc.queryForObject("select reject_category_code from tb_member_application where status_code = 'ESCALATED' order by application_id desc limit 1", String.class)).isEqualTo("STOLEN_PHOTO");
            JsonNode list = asAdmin("GET", "/v1/admin/signup-applications?status=ESCALATED", null).body().path("data");
            assertThat(list.path("content").get(0).path("userUuid").asString()).isEqualTo(uuid);
            assertThat(list.path("counts").path("ESCALATED").asInt()).isEqualTo(1);
            assertThat(asAdmin("POST", member + "/reject/decision", Map.of("decision", "UPHOLD")).status()).isEqualTo(200);
            assertThat(asUser("POST", "/v1/members/me/approval", null, userId, uuid, waiting).code()).isEqualTo("MEMBER-409-23");
            assertThat(asUser("POST", "/v1/members/me/approval/appeal", Map.of("content", "본인 사진입니다"), userId, uuid, waiting).status()).isEqualTo(200);
            assertThat(asAdmin("GET", "/v1/admin/signup-applications?appealOnly=true", null).body().path("data").path("content").size()).isEqualTo(1);
            assertThat(asAdmin("POST", member + "/appeal", Map.of("accept", true)).code()).isEqualTo("MEMBER-409-25");
            assertThat(asSuper("POST", member + "/appeal", Map.of("accept", true)).status()).isEqualTo(200);
            assertThat(statusOf(userId)).isEqualTo("NORMAL");
            assertThat(serviceMode(userId)).isEqualTo("MATCH");
            assertThat(asAdmin("POST", member + "/approve", null).code()).isEqualTo("MEMBER-409-08");
            assertThat(asUser("GET", "/v1/friends", null, userId, uuid, Map.of("X-User-Role", "ROLE_USER", "X-User-Status", "NORMAL")).status()).isEqualTo(200);
        } finally {
            approvalRequired = false;
        }
        signupAndActivate("nowait@example.com", "01011110502", "ci-nowait");
        assertThat(statusOf(jdbc.queryForObject("select max(user_id) from tb_user_profile", Long.class))).as("끄면 바로 정상").isEqualTo("NORMAL");
        reviewers.clear();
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
        // 분석가에게는 적은 수가 null 이라, 숫자를 비교할 때는 매니저로 읽는다
        Result result = asUser("GET", "/v1/admin/statistics" + path, null, 9_005L, "test-manager", Map.of("X-User-Role", "ROLE_MANAGER"));
        assertThat(result.status()).as("통계 응답: %s", result.body()).isEqualTo(200);
        return result.body().path("data");
    }

    private Result asAnalyst(String path) throws Exception {
        return asUser("GET", path, null, 9_004L, "test-analyst", Map.of("X-User-Role", "ROLE_ANALYST"));
    }

    private static long increase(JsonNode before, JsonNode after, String field) {
        return after.path(field).asLong() - before.path(field).asLong();
    }

    private String roleOf(String loginId) {
        return jdbc.queryForObject("select role_code from tb_user where login_id = ?", String.class, loginId);
    }

    private String uuidOf(String loginId) {
        return jdbc.queryForObject("select user_uuid from tb_user where login_id = ?", String.class, loginId);
    }

    @Autowired
    org.springframework.beans.factory.config.AutowireCapableBeanFactory beanFactory;

    @Autowired
    org.springframework.transaction.PlatformTransactionManager transactionManager;

    @Autowired
    com.nova.anonymousplanet.member.service.ChatService chatService;

    @Autowired
    com.nova.anonymousplanet.member.service.RecommendationService recommendationService;

    private static long fileCount() throws IOException {
        try (var paths = Files.walk(IMAGE_DIR)) {
            return paths.filter(Files::isRegularFile).count();
        }
    }

    @Autowired
    org.springframework.context.ApplicationEventPublisher events;

    @Test
    @DisplayName("프로필 코드는 DB에 Enum 이름이나 순번이 아니라 코드 값으로 저장한다")
    void storesProfileCodeValues() throws Exception {
        signupAndActivate("code@example.com", "01011110009", "ci-code");

        assertThat(jdbc.queryForMap("select * from tb_user_profile order by user_id desc limit 1"))
                .containsEntry("gender", "M").containsEntry("mbti", "ISTJ").containsEntry("bloodType", "A+")
                .containsEntry("educationLevel", "UNIVERSITY").containsEntry("jobCategory", "OFFICE").containsEntry("religion", "NONE");
    }

    @Test
    @DisplayName("샘플 데이터: auth 의 샘플 계정에 한 번만 붙이고, 만든 값을 서비스가 읽을 수 있으며, 실패하면 사진이 남지 않는다")
    void sampleData() throws IOException {
        var creator = beanFactory.createBean(com.nova.anonymousplanet.member.sample.SampleDataCreator.class);
        long profiles = count("SELECT COUNT(*) FROM tb_user_profile");
        long files = fileCount();

        // 다른 테스트에 섞이지 않게 확인한 뒤 되돌린다
        new org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            status.setRollbackOnly();
            creator.create(PASSWORD); // 샘플 계정이 없으면 건너뛴다
            assertThat(count("SELECT COUNT(*) FROM tb_user_profile")).isEqualTo(profiles);
            createSampleAccounts();
            creator.create(PASSWORD);
            creator.create(PASSWORD); // 이미 있으므로 다시 만들지 않는다
            assertThat(count("SELECT COUNT(*) FROM tb_user_profile")).isEqualTo(profiles + 60);
            assertThat(count("SELECT COUNT(*) FROM tb_chat_message WHERE sent_at > ?", java.time.LocalDateTime.now())).as("앞날에 보낸 대화").isZero();
            assertThat(count("SELECT COUNT(*) FROM tb_user_recommendation WHERE total_score > 100")).as("100점이 넘는 소개").isZero();

            for (int i = 1; i <= 4; i++) { // 직접 로그인해 볼 회원
                Long userId = userIdOf("member0" + i + "@example.com");
                var rooms = chatService.getRooms(userId, com.nova.anonymousplanet.member.constant.MemberModeCode.DATING);
                assertThat(rooms).hasSize(1);
                assertThat(rooms.getFirst().unreadCount()).isEqualTo(1);
                assertThat(rooms.getFirst().lastMessage().content()).isEqualTo("다음에 같이 가실래요?");
                assertThat(recommendationService.getToday(userId)).as("오늘 소개").isNotEmpty();
            }
        });

        assertThat(count("SELECT COUNT(*) FROM tb_user_profile")).isEqualTo(profiles);
        assertThat(fileCount()).as("되돌리면 파일도 지운다").isEqualTo(files);
    }

    /** auth 의 SampleAccountCreator 가 만드는 계정을 흉내 낸다 (관리자가 회원보다 먼저다) */
    private void createSampleAccounts() {
        for (String loginId : List.of("samplesuper", "sampleadmin", "samplemanager", "sampleanalyst")) {
            jdbc.update("insert into tb_user (user_uuid, login_id, email_hash, phone_number_hash, active_yn, location_agreed_yn, marketing_agreed_yn, privacy_agreed_yn,"
                    + " terms_agreed_yn, login_provider, report_count, role_code, status_code, created_at) values (?,?,?,?,'Y','N','N','Y','Y','LOCAL',0,'ROLE_MANAGER','NORMAL',now())",
                    java.util.UUID.randomUUID().toString(), loginId, loginId + "-email", loginId + "-phone");
        }
        for (int i = 0; i < 60; i++) {
            Map<String, Object> body = signupBody("member%02d@example.com".formatted(i + 1), "0100000%04d".formatted(i + 1), "sample-ci-%02d".formatted(i + 1));
            body.put("gender", i % 2 == 0 ? "M" : "F");
            body.put("birthDate", java.time.LocalDate.now().minusYears(i % 4 >= 2 ? 30 : 24).minusDays(40).toString());
            createAccount(body);
            jdbc.update("update tb_user set created_at = ? where user_id = ?", java.time.LocalDateTime.now().minusDays(20), userIdOf("member%02d@example.com".formatted(i + 1)));
        }
    }
}
