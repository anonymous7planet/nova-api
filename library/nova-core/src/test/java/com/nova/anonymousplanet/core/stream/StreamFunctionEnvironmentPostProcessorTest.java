package com.nova.anonymousplanet.core.stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class StreamFunctionEnvironmentPostProcessorTest {

    private final StreamFunctionEnvironmentPostProcessor processor = new StreamFunctionEnvironmentPostProcessor();

    @Test
    @DisplayName("함수 자동 찾기는 기본으로 끈다")
    void offByDefault() {
        StandardEnvironment environment = new StandardEnvironment();
        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(StreamFunctionEnvironmentPostProcessor.PROPERTY)).isEqualTo("false");
    }

    @Test
    @DisplayName("설정에 적은 값이 있으면 그 값을 쓴다")
    void configuredValueWins() {
        MockEnvironment environment = new MockEnvironment().withProperty(StreamFunctionEnvironmentPostProcessor.PROPERTY, "true");
        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(StreamFunctionEnvironmentPostProcessor.PROPERTY)).isEqualTo("true");
    }
}
