package com.nova.anonymousplanet.system.integration;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessage;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessageSender;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.system.dto.v1.CommonCodeResponse;
import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import com.nova.anonymousplanet.system.service.AdminCodeService;
import com.nova.anonymousplanet.system.service.CodeService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    @Autowired
    CodeService codeService;

    @Autowired
    AdminCodeService adminCodeService;

    @Autowired
    WebApplicationContext context;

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
    @DisplayName("관리자 API: 추가하면 공개 조회에 순서대로 나가고, 숨기면 빠지며, 활동은 Outbox 를 거쳐 보내진다")
    void adminCodes() throws Exception {
        List<String> sent = new CopyOnWriteArrayList<>();
        doAnswer(i -> {
            String payload = i.getArgument(0, OutboxMessage.class).payload();
            return payload.contains("CODE_") && sent.add(payload); // 다른 테스트의 활동은 세지 않는다
        }).when(outboxMessageSender).send(any());
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        UserContext.setUserInfo(new UserInfo(7L, "admin-uuid", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "10.0.0.1"));
        try {
            for (String[] code : new String[][]{{"R_BUSAN", "부산", "2"}, {"R_SEOUL", "서울", "1"}}) {
                mockMvc.perform(post("/v1/admin/codes").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"body\":{\"codeId\":\"%s\",\"groupCode\":\"REGION\",\"name\":\"%s\",\"nameEn\":\"City\",\"sortOrder\":%s}}".formatted((Object[]) code)))
                        .andExpect(status().isOk());
            }
            assertThat(codeService.getCodeTree("REGION", "ko")).extracting(CommonCodeResponse::codeName).containsExactly("서울", "부산");
            assertThat(jdbc.queryForMap("select created_by, created_at from tb_common_code where code_id = 'R_SEOUL'"))
                    .containsEntry("created_by", 7L).doesNotContainValue(null);

            mockMvc.perform(put("/v1/admin/codes/R_SEOUL/visibility").contentType(MediaType.APPLICATION_JSON).content("{\"body\":{\"visible\":false}}"))
                    .andExpect(status().isOk());
            assertThat(codeService.getCodeTree("REGION", "ko")).extracting(CommonCodeResponse::codeName).containsExactly("부산");
            assertThat(adminCodeService.getCodes("REGION")).hasSize(2);
        } finally {
            UserContext.clear();
        }
        for (int i = 0; i < 100 && sent.size() < 3; i++) {
            Thread.sleep(100); // OutboxRelay 가 1초마다 보낸다
        }
        assertThat(sent).hasSize(3).anyMatch(payload -> payload.contains("CODE_VISIBILITY_CHANGE") && payload.contains("R_SEOUL") && payload.contains("admin-uuid"));
    }

    @Test
    @DisplayName("팝업·배너: 등록하고 켜면 화면용 조회에 나가고, 상태별 목록·개수 제한·특수문자가 맞다")
    void displays() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul")).truncatedTo(ChronoUnit.SECONDS);
        UserContext.setUserInfo(new UserInfo(7L, "admin-uuid", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1"));
        try {
            // 순서, 모양, 대상, 시작, 종료
            Object[][] rows = {
                    {4, "CENTER_POPUP", "ALL", now.minusDays(1), now.plusDays(1)}, {1, "BOTTOM_POPUP", "ALL", now.minusDays(1), now.plusDays(1)},
                    {2, "CENTER_POPUP", "MEMBER", now.minusDays(1), now.plusDays(1)}, {3, "CENTER_POPUP", "ALL", now.minusDays(1), now.plusDays(1)},
                    {1, "TOP_BANNER", "ALL", now.minusDays(1), now.plusDays(1)}, {1, "TOP_BANNER", "GUEST", now.minusDays(1), now.plusDays(1)},
                    {2, "TOP_BANNER", "ALL", now.minusDays(1), now.plusDays(1)},
                    {0, "CENTER_POPUP", "ALL", now.plusDays(1), now.plusDays(2)}, {0, "CENTER_POPUP", "ALL", now.minusDays(2), now.minusDays(1)}};
            DateTimeFormatter format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            for (int i = 0; i < rows.length; i++) {
                Object[] r = rows[i];
                mockMvc.perform(post("/v1/admin/displays").contentType(MediaType.APPLICATION_JSON).content("""
                        {"body":{"site":"NOVA_APP","shape":"%s","audience":"%s","title":"T%d & <b>","titleEn":"E%d","content":"첫 줄\\n\\"둘째\\" 줄","contentEn":"C",
                        "buttonText":"보기","buttonTextEn":"See","linkUrl":"/a?x=1&y=2","startAt":"%s","endAt":"%s","sortOrder":%d}}"""
                        .formatted(r[1], r[2], i, i, format.format((LocalDateTime) r[3]), format.format((LocalDateTime) r[4]), (int) r[0] + 1))).andExpect(status().isOk());
            }
            mockMvc.perform(get("/v1/displays?site=NOVA_APP")).andExpect(jsonPath("$..popups[*]").isEmpty()); // 처음에는 꺼져 있다
            for (Long id : jdbc.queryForList("select display_id from tb_display", Long.class)) {
                mockMvc.perform(put("/v1/admin/displays/" + id + "/visibility").contentType(MediaType.APPLICATION_JSON).content("{\"body\":{\"visible\":true}}"))
                        .andExpect(status().isOk());
            }

            mockMvc.perform(get("/v1/displays?site=NOVA_APP&loggedIn=true")).andExpect(status().isOk())
                    .andExpect(jsonPath("$..popups[*].title").value(contains("T1 & <b>", "T2 & <b>", "T3 & <b>")))
                    .andExpect(jsonPath("$..banners[*].title").value(contains("T4 & <b>", "T6 & <b>")))
                    .andExpect(jsonPath("$..popups[0].content").value(contains("첫 줄\n\"둘째\" 줄")))
                    .andExpect(jsonPath("$..popups[0].linkUrl").value(contains("/a?x=1&y=2")));
            mockMvc.perform(get("/v1/displays?site=NOVA_APP").header("Accept-Language", "en"))
                    .andExpect(jsonPath("$..popups[*].title").value(contains("E1", "E3", "E0")))
                    .andExpect(jsonPath("$..banners[*].title").value(contains("E5", "E4")));
            mockMvc.perform(get("/v1/displays?site=NOVA_WEB&loggedIn=true")).andExpect(status().isOk())
                    .andExpect(jsonPath("$..displayId").value(hasSize(0))); // 앱용은 광고 사이트에 나가지 않는다
            for (String[] expected : new String[][]{{"ACTIVE", "7"}, {"SCHEDULED", "1"}, {"ENDED", "1"}, {"HIDDEN", "0"}}) {
                mockMvc.perform(get("/v1/admin/displays?site=NOVA_APP&status=" + expected[0]))
                        .andExpect(jsonPath("$..status").value(hasSize(Integer.parseInt(expected[1]))));
            }
            mockMvc.perform(get("/v1/admin/displays?contentType=IMAGE")).andExpect(jsonPath("$..displayId").value(hasSize(0)));
            mockMvc.perform(get("/v1/admin/displays?contentType=TEXT&shape=TOP_BANNER&size=2")).andExpect(jsonPath("$..titleEn").value(contains("E6", "E5")));
            mockMvc.perform(get("/v1/admin/displays?shape=TOP_BANNER&size=2")).andExpect(jsonPath("$..titleEn").value(contains("E6", "E5")));
            assertThat(jdbc.queryForList("select distinct created_by from tb_display", Long.class)).containsExactly(7L);
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("공지사항: 공개하고 게시 일시가 된 것만 고정·최신 순으로 나가고, 긴 본문과 특수문자를 지킨다")
    void notices() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Seoul")).truncatedTo(ChronoUnit.SECONDS);
        DateTimeFormatter format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        String content = "😀 a & b\n" + "가".repeat(4990);
        UserContext.setUserInfo(new UserInfo(7L, "admin-uuid", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1"));
        try {
            Object[][] rows = {{false, now.minusDays(2)}, {true, now.minusDays(3)}, {false, now.minusDays(1)}, {true, now.plusDays(1)}, {false, now.minusDays(1)}};
            for (int i = 0; i < rows.length; i++) {
                mockMvc.perform(post("/v1/admin/notices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"body":{"site":"NOVA_APP","title":"N%d & <b>","titleEn":"E","content":"%s","contentEn":"C","pinned":%s,"publishAt":"%s"}}"""
                        .formatted(i, content.replace("\n", "\\n"), rows[i][0], format.format((LocalDateTime) rows[i][1])))).andExpect(status().isOk());
            }
            List<Long> ids = jdbc.queryForList("select notice_id from tb_notice order by notice_id", Long.class);
            for (Long id : ids.subList(0, 4)) { // 마지막 것은 숨긴 채로 둔다
                mockMvc.perform(put("/v1/admin/notices/" + id + "/visibility").contentType(MediaType.APPLICATION_JSON).content("{\"body\":{\"visible\":true}}"))
                        .andExpect(status().isOk());
            }

            mockMvc.perform(get("/v1/notices?site=NOVA_APP")).andExpect(status().isOk())
                    .andExpect(jsonPath("$..title").value(contains("N1 & <b>", "N2 & <b>", "N0 & <b>")));
            mockMvc.perform(get("/v1/notices/" + ids.get(0))).andExpect(status().isOk()).andExpect(jsonPath("$..content").value(contains(content)));
            mockMvc.perform(get("/v1/notices/" + ids.get(3))).andExpect(status().isNotFound());
            mockMvc.perform(get("/v1/notices/" + ids.get(4))).andExpect(status().isNotFound());
            for (String[] expected : new String[][]{{"ACTIVE", "3"}, {"SCHEDULED", "1"}, {"HIDDEN", "1"}}) {
                mockMvc.perform(get("/v1/admin/notices?site=NOVA_APP&status=" + expected[0]))
                        .andExpect(jsonPath("$..noticeId").value(hasSize(Integer.parseInt(expected[1]))));
            }

            // 광고 사이트용은 광고 사이트에만, 앱용은 앱에만 나간다
            Long webId = ids.get(2);
            mockMvc.perform(put("/v1/admin/notices/" + webId).contentType(MediaType.APPLICATION_JSON).content("""
                    {"body":{"site":"NOVA_WEB","title":"광고 사이트 공지","titleEn":"E","content":"본문","contentEn":"C","pinned":false,"publishAt":"%s"}}"""
                    .formatted(format.format(now.minusDays(1))))).andExpect(status().isOk());
            mockMvc.perform(get("/v1/notices?site=NOVA_WEB")).andExpect(jsonPath("$..title").value(contains("광고 사이트 공지")));
            mockMvc.perform(get("/v1/notices?site=NOVA_APP")).andExpect(jsonPath("$..title").value(contains("N1 & <b>", "N0 & <b>")));

            mockMvc.perform(delete("/v1/admin/notices/" + ids.get(0))).andExpect(status().isOk());
            mockMvc.perform(get("/v1/notices/" + ids.get(0))).andExpect(status().isNotFound());
            mockMvc.perform(delete("/v1/admin/notices/" + ids.get(0))).andExpect(status().isNotFound());
            assertThat(jdbc.queryForObject("select count(*) from tb_notice", Integer.class)).isEqualTo(4);
        } finally {
            UserContext.clear();
        }
    }

    @Test
    @DisplayName("FAQ: 공개한 것만 사이트·분류별로 순서대로 나가고, 긴 답변과 특수문자를 지킨다")
    void faqs() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        String answer = "😀 a & b\n" + "가".repeat(1990);
        UserContext.setUserInfo(new UserInfo(7L, "admin-uuid", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1"));
        try {
            // 사이트, 분류, 순서
            Object[][] rows = {{"NOVA_WEB", "SERVICE", 2}, {"NOVA_WEB", "ACCOUNT", 1}, {"NOVA_WEB", "SERVICE", 2}, {"NOVA_APP", "SERVICE", 0}, {"NOVA_WEB", "SERVICE", 0}};
            for (int i = 0; i < rows.length; i++) {
                mockMvc.perform(post("/v1/admin/faqs").contentType(MediaType.APPLICATION_JSON).content("""
                        {"body":{"site":"%s","category":"%s","question":"Q%d & <b>","questionEn":"E%d","answer":"%s","answerEn":"A","sortOrder":%d}}"""
                        .formatted(rows[i][0], rows[i][1], i, i, answer.replace("\n", "\\n"), rows[i][2]))).andExpect(status().isOk());
            }
            mockMvc.perform(get("/v1/faqs?site=NOVA_WEB")).andExpect(jsonPath("$..faqId").value(hasSize(0))); // 처음에는 숨긴 상태다
            List<Long> ids = jdbc.queryForList("select faq_id from tb_faq order by faq_id", Long.class);
            for (Long id : ids.subList(0, 4)) { // 마지막 것은 숨긴 채로 둔다
                mockMvc.perform(put("/v1/admin/faqs/" + id + "/visibility").contentType(MediaType.APPLICATION_JSON).content("{\"body\":{\"visible\":true}}"))
                        .andExpect(status().isOk());
            }

            mockMvc.perform(get("/v1/faqs?site=NOVA_WEB")).andExpect(status().isOk())
                    .andExpect(jsonPath("$..question").value(contains("Q1 & <b>", "Q0 & <b>", "Q2 & <b>")))
                    .andExpect(jsonPath("$..answer").value(contains(answer, answer, answer)));
            mockMvc.perform(get("/v1/faqs?site=NOVA_WEB&category=SERVICE").header("Accept-Language", "en"))
                    .andExpect(jsonPath("$..question").value(contains("E0", "E2")));
            mockMvc.perform(get("/v1/faqs?site=NOVA_APP")).andExpect(jsonPath("$..question").value(contains("Q3 & <b>")));
            mockMvc.perform(get("/v1/admin/faqs?site=NOVA_WEB&visible=false")).andExpect(jsonPath("$..question").value(contains("Q4 & <b>")));
            mockMvc.perform(get("/v1/admin/faqs?size=100")).andExpect(jsonPath("$..faqId").value(hasSize(5)));

            mockMvc.perform(delete("/v1/admin/faqs/" + ids.get(0))).andExpect(status().isOk());
            mockMvc.perform(get("/v1/admin/faqs/" + ids.get(0))).andExpect(status().isNotFound());
            assertThat(jdbc.queryForObject("select count(*) from tb_faq", Integer.class)).isEqualTo(4);
        } finally {
            UserContext.clear();
        }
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
