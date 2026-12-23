package com.nova.anonymousplanet.discovery.logging;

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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery.logging
 * fileName : DiscoveryServerLogbackConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * discovery 서버 logback-spring.xml 이 프로필마다 맞는 출력과 로그 레벨에 연결되는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * 2026-12-16      Jinhong Min      staging·prod 파일 로그 검증 추가
 * ==============================================
 */
@SuppressWarnings("unchecked")
class DiscoveryServerLogbackConfigurationTest {

    private static final String SERVICE_NAME = "nova-discovery-test";

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"staging", "prod"})
    @DisplayName("staging·prod: 파일에 쓰고 ERROR 는 오류 파일에도 쓴다. 경로는 nova.logging.base-dir 를 따른다")
    void serverProfilesWriteToFiles(String profile) throws IOException {
        initialize(profile);

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactlyInAnyOrder("FILE", "ERROR_FILE");
        LoggerFactory.getLogger(getClass()).warn("discovery warn test");
        LoggerFactory.getLogger(getClass()).error("discovery error test");
        Path serviceDir = logDir.resolve(SERVICE_NAME);
        assertThat(Files.readString(serviceDir.resolve(SERVICE_NAME + ".log")))
                .contains("discovery warn test", "discovery error test");
        assertThat(Files.readString(serviceDir.resolve(SERVICE_NAME + "-error.log")))
                .contains("discovery error test").doesNotContain("discovery warn test");
    }

    @Test
    @DisplayName("파일 로그는 크기로도 나누고 전체 용량 상한이 있다")
    void fileLogsAreSizeCapped() {
        initialize("prod");

        assertSizeCapped(rootAppender("FILE"), "FILE");
        assertSizeCapped(rootAppender("ERROR_FILE"), "ERROR_FILE");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"local", "docker", "dev"})
    @DisplayName("local·docker·dev: 콘솔에 쓴다")
    void consoleProfiles(String profile) {
        initialize(profile);

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactly("CONSOLE");
    }

    @Test
    @DisplayName("프로필을 여러 개 켜도(prod,peer1) prod 설정이 적용된다")
    void multipleProfiles() {
        initialize("prod", "peer1");

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactlyInAnyOrder("FILE", "ERROR_FILE");
        assertThat(level(Logger.ROOT_LOGGER_NAME)).isEqualTo(Level.WARN);
        assertThat(level("com.netflix.eureka")).isEqualTo(Level.WARN);
    }

    @Test
    @DisplayName("환경 프로필이 없으면 local 설정(콘솔)을 쓴다")
    void noProfileFallsBackToLocal() {
        initialize();

        assertThat(appenderNames(Logger.ROOT_LOGGER_NAME)).containsExactly("CONSOLE");
        assertThat(level(Logger.ROOT_LOGGER_NAME)).isEqualTo(Level.INFO);
        assertThat(level("com.netflix.eureka")).isEqualTo(Level.INFO);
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
        // 같은 JVM 에서 서버를 띄운 테스트가 먼저 돌면 "이미 초기화됨" 표시가 남아 설정을 건너뛴다
        loggingSystem.cleanUp();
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
