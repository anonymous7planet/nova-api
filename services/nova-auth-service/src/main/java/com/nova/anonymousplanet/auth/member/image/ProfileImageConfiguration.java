package com.nova.anonymousplanet.auth.member.image;

import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.auth.storage.LocalFileStorage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.image
 * fileName : ProfileImageConfiguration
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 빈 등록. 파일 저장소는 다른 구현(S3 등)이 있으면 그것을 쓴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
@EnableConfigurationProperties(ProfileImageProperties.class)
public class ProfileImageConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public FileStorage fileStorage(ProfileImageProperties properties) {
        return new LocalFileStorage(Path.of(properties.dir()));
    }

    @Bean
    public ProfileImageProcessor profileImageProcessor(ProfileImageProperties properties) {
        return new ProfileImageProcessor(properties.maxSide(), properties.quality());
    }
}
