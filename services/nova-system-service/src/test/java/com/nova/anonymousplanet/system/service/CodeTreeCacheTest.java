package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 공통 코드 트리 캐시: 캐시를 켜도 언어가 섞이지 않는다 */
class CodeTreeCacheTest {

    @Test
    @DisplayName("같은 그룹이라도 언어마다 따로 캐시한다")
    void cachedPerLanguage() {
        try (var context = new AnnotationConfigApplicationContext(CacheConfiguration.class)) {
            CodeService codeService = context.getBean(CodeService.class);
            CommonCodeRepository repository = context.getBean(CommonCodeRepository.class);
            when(repository.findRootCodesByGroupCode("HOBBY")).thenReturn(List.of(
                    CommonCodeEntity.create("H_SOCCER", "HOBBY", "축구", "Soccer", "サッカー", "足球", null, 1)));

            assertThat(codeService.getCodeTree("HOBBY", "ko").getFirst().codeName()).isEqualTo("축구");
            assertThat(codeService.getCodeTree("HOBBY", "en").getFirst().codeName()).isEqualTo("Soccer");
            assertThat(codeService.getCodeTree("HOBBY", "en").getFirst().codeName()).isEqualTo("Soccer");

            verify(repository, times(2)).findRootCodesByGroupCode("HOBBY"); // 언어마다 한 번씩만 조회
        }
    }

    @Configuration
    @EnableCaching
    @Import(CodeService.class)
    static class CacheConfiguration {

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager();
        }

        @Bean
        CommonCodeRepository commonCodeRepository() {
            return mock(CommonCodeRepository.class);
        }
    }
}
