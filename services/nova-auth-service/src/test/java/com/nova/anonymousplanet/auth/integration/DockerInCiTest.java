package com.nova.anonymousplanet.auth.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.testcontainers.DockerClientFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 통합 테스트는 Docker 가 없으면 건너뛴다(내 PC 편의). 자동 검사(CI)에서도 조용히 건너뛰면
 * 확인하지 않은 채 통과한 것처럼 보이므로, CI 에서는 Docker 가 없으면 실패시킨다. (GitHub Actions 는 CI=true 를 넣어 준다)
 */
class DockerInCiTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "CI", matches = "true")
    @DisplayName("CI 에서는 Docker 가 있어야 한다 (통합 테스트가 빠지지 않도록)")
    void dockerIsAvailable() {
        assertThat(DockerClientFactory.instance().isDockerAvailable()).isTrue();
    }
}
