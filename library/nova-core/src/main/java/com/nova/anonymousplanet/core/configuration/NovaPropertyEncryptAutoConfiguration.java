package com.nova.anonymousplanet.core.configuration;

import com.ulisesbocchio.jasyptspringboot.annotation.EnableEncryptableProperties;
import org.jasypt.encryption.StringEncryptor;
import org.jasypt.encryption.pbe.PooledPBEStringEncryptor;
import org.jasypt.encryption.pbe.config.SimpleStringPBEConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.configuration
 * fileName : NovaPropertyEncryptAutoConfiguration
 * author : Jinhong Min
 * date : 2026-03-18
 * description :
 * 설정 값 암호화(Jasypt, ENC(...)) 복호화기 등록
 * - jasypt.encryptor.password가 있을 때만 켜진다.
 * - 이미 암호화된 설정 값과 호환되도록 기존 알고리즘(PBEWithMD5AndDES)을 유지한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-18      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환 (PropertyEncryptConfiguration → NovaPropertyEncryptAutoConfiguration), 비밀번호가 있을 때만 켜지도록 변경
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnClass(StringEncryptor.class)
@ConditionalOnProperty(prefix = "jasypt.encryptor", name = "password")
@EnableEncryptableProperties // application.yml 등에서 ENC( ... )로 감싼 값을 찾아 복호화
public class NovaPropertyEncryptAutoConfiguration {

    @Bean("jasyptStringEncryptor")
    @ConditionalOnMissingBean(name = "jasyptStringEncryptor")
    public StringEncryptor jasyptStringEncryptor(@Value("${jasypt.encryptor.password}") String encryptKey) {
        // PooledPaddedStringEncryptor 대신 PooledPBEStringEncryptor 사용
        PooledPBEStringEncryptor encryptor = new PooledPBEStringEncryptor();
        SimpleStringPBEConfig config = new SimpleStringPBEConfig();

        config.setPassword(encryptKey);
        config.setAlgorithm("PBEWithMD5AndDES");
        config.setKeyObtentionIterations("1000");
        config.setPoolSize("1");
        config.setProviderName("SunJCE");
        config.setSaltGeneratorClassName("org.jasypt.salt.RandomSaltGenerator");
        config.setIvGeneratorClassName("org.jasypt.iv.NoIvGenerator");
        config.setStringOutputType("base64");

        encryptor.setConfig(config);
        return encryptor;
    }
}
