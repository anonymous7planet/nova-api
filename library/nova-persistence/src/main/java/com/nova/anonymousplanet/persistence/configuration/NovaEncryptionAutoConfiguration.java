package com.nova.anonymousplanet.persistence.configuration;

import com.nova.anonymousplanet.persistence.crypto.EncryptionProperties;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.configuration
 * fileName : NovaEncryptionAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 개인정보 암호화 빈 등록.
 * nova.secret.encryption.key가 설정된 서비스에서만 {@link EncryptionProvider}를 만든다.
 * 키나 salt가 잘못되면 애플리케이션이 시작되지 않는다(잘못된 키로 데이터가 쌓이는 것을 막기 위함).
 * 서비스가 EncryptionProvider를 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Claude          최초 생성 (EncryptionConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "nova.secret.encryption", name = "key")
@EnableConfigurationProperties(EncryptionProperties.class)
public class NovaEncryptionAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public EncryptionProvider encryptionProvider(EncryptionProperties properties) {
        return new EncryptionProvider(properties);
    }
}
