package com.nova.anonymousplanet.member.sample;

import lombok.extern.slf4j.Slf4j;
import java.time.Duration;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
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
 * packageName : com.nova.anonymousplanet.member.sample
 * fileName : SampleDataInitializer
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 데이터를 켰을 때만 등록되고, 서버가 켜질 때 샘플 데이터를 만든다. local·docker 가 아니면 서버 시작을 막는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@ConditionalOnBooleanProperty("nova.sample-data.enabled")
@EnableConfigurationProperties(SampleDataProperties.class)
@Import(SampleDataCreator.class)
@Order(2) // 첫 관리자(InitialAdminInitializer)를 먼저 만든다. 샘플 최고관리자가 먼저 생기면 첫 관리자가 만들어지지 않는다
public class SampleDataInitializer implements ApplicationRunner {

    private static final int MAX_ATTEMPTS = 12;
    Duration retryDelay = Duration.ofSeconds(10); // 테스트에서 줄인다

    private final SampleDataProperties properties;
    private final SampleDataCreator creator;

    public SampleDataInitializer(SampleDataProperties properties, SampleDataCreator creator, Environment environment) {
        if (!environment.acceptsProfiles(Profiles.of("(local | docker) & !dev & !staging & !prod"))) {
            throw new IllegalStateException("샘플 데이터는 local, docker 프로필에서만 켤 수 있습니다: NOVA_SAMPLEDATA_ENABLED 를 지우세요.");
        }
        this.properties = properties;
        this.creator = creator;
    }

    /**
     * auth 는 서비스 목록을 30초마다 새로 읽으므로, 막 켜진 member 의 요청은 잠시 거절된다. 그래서 다시 시도한다.
     * 끝내 안 되면 서버는 그대로 두고 샘플 데이터만 건너뛴다.
     */
    @Override
    public void run(ApplicationArguments args) throws InterruptedException {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                creator.create(properties.password()); // 한 트랜잭션이라 실패하면 아무것도 남지 않는다
                return;
            } catch (RemoteServiceException | ServerException e) {
                log.warn("auth 를 아직 부를 수 없어 샘플 데이터를 잠시 뒤에 만듭니다 ({}/{}): {}", attempt, MAX_ATTEMPTS, e.getMessage());
                Thread.sleep(retryDelay.toMillis());
            }
        }
        log.warn("샘플 데이터를 만들지 못했습니다. auth 가 켜져 있는지 확인하고 member 를 다시 켜세요.");
    }
}
