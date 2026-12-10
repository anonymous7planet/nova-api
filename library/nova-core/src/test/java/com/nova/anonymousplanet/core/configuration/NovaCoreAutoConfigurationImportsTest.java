package com.nova.anonymousplanet.core.configuration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaCoreAutoConfigurationImportsTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * nova-core의 auto-configuration이 등록 파일(AutoConfiguration.imports)에 올라 있는지 검증 (패키지 스캔 없이 켜지는 근거)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaCoreAutoConfigurationImportsTest {

    @Test
    @DisplayName("AutoConfiguration.imports에 nova-core 설정이 모두 등록되어 있다")
    void registeredInImportsFile() {
        Iterable<String> candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader());

        assertThat(candidates).contains(
                NovaJacksonAutoConfiguration.class.getName(),
                NovaPropertyEncryptAutoConfiguration.class.getName());
    }
}
