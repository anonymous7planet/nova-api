package com.nova.anonymousplanet.auth.signup.sample;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.signup.sample
 * fileName : SampleAccountInitializer
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 데이터를 켰을 때만 등록되고, 서버가 켜질 때 샘플 데이터를 만든다. local·docker 가 아니면 서버 시작을 막는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@ConditionalOnBooleanProperty("nova.sample-data.enabled")
@EnableConfigurationProperties(SampleDataProperties.class)
@Import(SampleAccountCreator.class)
@Order(2) // 첫 관리자(InitialAdminInitializer)를 먼저 만든다. 샘플 최고관리자가 먼저 생기면 첫 관리자가 만들어지지 않는다
public class SampleAccountInitializer implements ApplicationRunner {

    private final SampleDataProperties properties;
    private final SampleAccountCreator creator;

    public SampleAccountInitializer(SampleDataProperties properties, SampleAccountCreator creator, Environment environment) {
        if (!environment.acceptsProfiles(Profiles.of("(local | docker) & !dev & !staging & !prod"))) {
            throw new IllegalStateException("샘플 데이터는 local, docker 프로필에서만 켤 수 있습니다: NOVA_SAMPLEDATA_ENABLED 를 지우세요.");
        }
        this.properties = properties;
        this.creator = creator;
    }

    @Override
    public void run(ApplicationArguments args) {
        creator.create(properties.password());
    }
}
