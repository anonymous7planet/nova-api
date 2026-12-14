package com.nova.anonymousplanet.gateway.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.AppenderBase;
import ch.qos.logback.core.AsyncAppenderBase;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import ch.qos.logback.core.status.Status;
import ch.qos.logback.core.util.FileSize;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.logback.LogbackLoggingSystem;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.logging
 * fileName : GatewayLogbackConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 게이트웨이 logback-spring.xml 이 프로필마다 일반·접근·느린 요청·오류 로그를 맞는 출력에 연결하는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
@SuppressWarnings("unchecked")
class GatewayLogbackConfigurationTest {

    private static final String SERVICE_NAME = "nova-gateway-test";

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"dev", "staging", "prod"})
    @DisplayName("서버 프로필: 일반·접근·느린 요청·오류 로그가 각자 파일 출력에 연결되고 파일이 생긴다")
    void serverProfilesWriteToFiles(String profile) {
        initialize(profile);

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactlyInAnyOrder("ASYNC_APP", "ASYNC_ERROR");
        assertThat(appenderNames("access.log")).containsExactly("ASYNC_ACCESS");
        assertThat(appenderNames("slow.log")).containsExactly("ASYNC_SLOW");
        assertThat(appenderNames("error.log")).containsExactly("ASYNC_ERROR");

        LoggerFactory.getLogger(getClass()).warn("gateway logback profile test");
        assertThat(Files.exists(logDir.resolve(SERVICE_NAME).resolve(SERVICE_NAME + ".json"))).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"local", "docker"})
    @DisplayName("로컬 프로필: 콘솔에 출력하고 접근·느린 요청·오류 로그는 파일에도 남긴다")
    void localProfiles(String profile) {
        initialize(profile);

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactlyInAnyOrder("CONSOLE", "ASYNC_ERROR");
        assertThat(appenderNames("access.log")).containsExactlyInAnyOrder("ASYNC_ACCESS", "CONSOLE");
    }

    @Test
    @DisplayName("프로필을 여러 개 켜도(prod,swagger) prod 설정이 적용된다")
    void multipleProfiles() {
        initialize("prod", "swagger");

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactlyInAnyOrder("ASYNC_APP", "ASYNC_ERROR");
        assertThat(level(Logger.ROOT_LOGGER_NAME)).isEqualTo(Level.WARN);
    }

    @Test
    @DisplayName("환경 프로필이 없으면 local 설정(콘솔)을 쓴다")
    void noProfileFallsBackToLocal() {
        initialize();

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).contains("CONSOLE");
        assertThat(level("com.nova.anonymousplanet")).isEqualTo(Level.DEBUG);
    }

    @Test
    @DisplayName("파일 로그는 크기로도 나누고 전체 용량 상한이 있다")
    void fileLogsAreSizeCapped() {
        initialize("prod");

        assertSizeCapped(rootAppender("ASYNC_APP"), "APP_FILE");
        assertSizeCapped(rootAppender("ASYNC_ERROR"), "ERROR_FILE");
        assertSizeCapped(loggerContext.getLogger("access.log").getAppender("ASYNC_ACCESS"), "ACCESS_FILE");
        assertSizeCapped(loggerContext.getLogger("slow.log").getAppender("ASYNC_SLOW"), "SLOW_FILE");
    }

    @Test
    @DisplayName("logback 종료 훅(무조건 대기)을 등록하지 않는다")
    void noShutdownHook() {
        initialize("prod");

        assertNoShutdownHookConfigured();
    }

    private final LoggerContext loggerContext = (LoggerContext) LoggerFactory.getILoggerFactory();
    private final LogbackLoggingSystem loggingSystem = new LogbackLoggingSystem(getClass().getClassLoader());

    @TempDir
    Path logDir;

    @AfterEach
    void tearDown() {
        // 파일 핸들을 닫아야 임시 폴더를 지울 수 있다
        loggingSystem.cleanUp();
        loggerContext.reset();
    }

    /** profiles 가 비어 있으면 프로필 없이(default) 시작한 경우 */
    private void initialize(String... profiles) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.application.name", SERVICE_NAME)
                .withProperty("nova.logging.base-dir", logDir.toString());
        if (profiles.length > 0) {
            environment.setProperty("spring.profiles.active", String.join(",", profiles));
            environment.setActiveProfiles(profiles);
        }
        // 같은 JVM 에서 먼저 돈 @SpringBootTest 가 logback 을 "초기화됨"으로 표시해 두면 initialize 가 건너뛰어진다 → 먼저 정리
        loggingSystem.cleanUp();
        loggerContext.reset();
        loggerContext.getStatusManager().clear();
        loggingSystem.beforeInitialize();
        loggingSystem.initialize(new LoggingInitializationContext(environment), "classpath:logback-spring.xml", null);
    }

    private List<String> appenderNames(String loggerName) {
        List<String> names = new ArrayList<>();
        loggerContext.getLogger(loggerName).iteratorForAppenders().forEachRemaining(a -> names.add(a.getName()));
        return names;
    }

    private Level level(String loggerName) {
        return loggerContext.getLogger(loggerName).getEffectiveLevel();
    }

    /** 비동기 출력이면 안쪽 파일 출력까지 내려가서 용량 제한을 확인한다 */
    private void assertSizeCapped(Appender<ILoggingEvent> appender, String innerName) {
        Appender<ILoggingEvent> target = appender instanceof AsyncAppenderBase<ILoggingEvent> async
                ? async.getAppender(innerName) : appender;
        assertThat(target).as(innerName).isInstanceOf(RollingFileAppender.class);
        Object policy = ((RollingFileAppender<ILoggingEvent>) target).getRollingPolicy();
        assertThat(policy).as(innerName + " 분할 방식").isInstanceOf(SizeAndTimeBasedRollingPolicy.class);
        assertThat((FileSize) ReflectionTestUtils.getField(policy, "totalSizeCap")).as(innerName + " 전체 용량 상한").isNotNull();
        assertThat(((FileSize) ReflectionTestUtils.getField(policy, "totalSizeCap")).getSize()).isPositive();
    }

    private Appender<ILoggingEvent> rootAppender(String name) {
        return loggerContext.getLogger(Logger.ROOT_LOGGER_NAME).getAppender(name);
    }

    private void assertNoShutdownHookConfigured() {
        List<Status> statuses = loggerContext.getStatusManager().getCopyOfStatusList();
        assertThat(statuses).extracting(Status::getMessage)
                .noneMatch(message -> message.toLowerCase().contains("shutdownhook") || message.toLowerCase().contains("shutdown hook"));
    }
}
