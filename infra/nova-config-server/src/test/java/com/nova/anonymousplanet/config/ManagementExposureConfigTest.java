package com.nova.anonymousplanet.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.DisplayName;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * config-server 관리 엔드포인트 노출 목록에 위험한 항목이 없는지 확인
 * - shutdown: HTTP 요청 한 번으로 서버를 끌 수 있다
 * - httptrace: Boot 3부터 없는 이름 (적어 두면 헷갈리기만 한다)
 */
class ManagementExposureConfigTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"application-local.yml", "application-docker.yml"})
    @DisplayName("관리 엔드포인트 노출 목록에 shutdown·httptrace 가 없다")
    void noDangerousEndpoints(String file) throws Exception {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
        Object include = sources.stream()
                .map(source -> source.getProperty("management.endpoints.web.exposure.include"))
                .filter(value -> value != null)
                .findFirst()
                .orElseThrow();

        List<String> endpoints = Arrays.stream(include.toString().split(",")).map(String::trim).toList();

        assertThat(endpoints).contains("health").doesNotContain("shutdown", "httptrace");
    }
}
