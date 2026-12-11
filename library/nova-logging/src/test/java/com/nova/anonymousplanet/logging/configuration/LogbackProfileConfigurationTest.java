package com.nova.anonymousplanet.logging.configuration;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.Appender;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.configuration
 * fileName : LogbackProfileConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * logback-spring.xml 이 프로필마다 맞는 출력(콘솔 또는 파일+오류 파일)을 연결하는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
class LogbackProfileConfigurationTest {

    private static final String SERVICE_NAME = "nova-test-service";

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

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"dev", "staging", "prod"})
    @DisplayName("서버 프로필: 루트 로거가 파일·오류 파일 출력에 연결되고 로그 파일이 생긴다")
    void serverProfilesWriteToFiles(String profile) {
        initialize(profile);

        assertThat(rootAppenderNames()).containsExactlyInAnyOrder("ASYNC_FILE", "ASYNC_ERROR");

        LoggerFactory.getLogger(getClass()).warn("logback profile test");
        assertThat(Files.exists(logDir.resolve(SERVICE_NAME).resolve(SERVICE_NAME + ".log"))).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"local", "docker"})
    @DisplayName("로컬 프로필: 루트 로거가 콘솔 출력에 연결된다")
    void localProfilesWriteToConsole(String profile) {
        initialize(profile);

        assertThat(rootAppenderNames()).containsExactly("CONSOLE");
    }

    @Test
    @DisplayName("staging: 예전 이름(stage)으로 돌아가면 출력이 하나도 없게 되므로 출력이 1개 이상이어야 한다")
    void stagingHasAtLeastOneAppender() {
        initialize("staging");

        assertThat(rootAppenderNames()).isNotEmpty();
    }

    private void initialize(String profile) {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.profiles.active", profile)
                .withProperty("spring.application.name", SERVICE_NAME)
                .withProperty("nova.logging.base-dir", logDir.toString());
        environment.setActiveProfiles(profile);

        loggingSystem.beforeInitialize();
        loggingSystem.initialize(new LoggingInitializationContext(environment), "classpath:logback-spring.xml", null);
    }

    private List<String> rootAppenderNames() {
        Logger root = loggerContext.getLogger(Logger.ROOT_LOGGER_NAME);
        List<String> names = new ArrayList<>();
        for (Iterator<Appender<ch.qos.logback.classic.spi.ILoggingEvent>> it = root.iteratorForAppenders(); it.hasNext(); ) {
            names.add(it.next().getName());
        }
        return names;
    }
}
