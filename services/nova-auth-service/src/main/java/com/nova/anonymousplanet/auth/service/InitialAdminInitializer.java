package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.InitialAdminProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InitialAdminInitializer
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 서버가 켜질 때 관리자(ADMIN)가 한 명도 없으면 설정한 첫 관리자 계정을 만든다. 이미 있거나 설정이 없으면 아무것도 하지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(InitialAdminProperties.class)
public class InitialAdminInitializer implements ApplicationRunner {

    private final InitialAdminProperties properties;
    private final UserAuthService userAuthService;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            log.debug("첫 관리자 설정(NOVA_ADMIN_EMAIL·NOVA_ADMIN_PASSWORD)이 없어 건너뜀");
            return;
        }
        userAuthService.createInitialAdminIfAbsent(properties.email().trim(), properties.password());
    }
}
