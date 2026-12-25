package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.InitialAdminProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InitialAdminInitializer
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 서버가 켜질 때 최고관리자(SYSTEM)가 한 명도 없으면 설정한 첫 관리자 계정을 만든다. 아이디 없는 예전 관리자에게는 아이디를 붙인다. 설정이 없으면 아무것도 하지 않는다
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
@Order(1) // 샘플 데이터(2)보다 먼저. 샘플 최고관리자가 먼저 생기면 첫 관리자를 만들지 않는다
public class InitialAdminInitializer implements ApplicationRunner {

    private final InitialAdminProperties properties;
    private final UserAuthService userAuthService;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isConfigured()) {
            log.debug("첫 관리자 설정(NOVA_ADMIN_LOGIN_ID)이 없어 건너뜀");
            return;
        }
        userAuthService.prepareInitialAdmin(properties.loginId().trim(), properties.password());
    }
}
