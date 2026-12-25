package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.configuration.SignupAgeProperties;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SignupAgePolicy
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 나이 확인. 이미 가입한 회원에게는 적용하지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(SignupAgeProperties.class)
public class SignupAgePolicy {

    /** 서버 시간대와 상관없이 한국 날짜로 센다. 생일 당일부터 한 살 많다 */
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final SignupAgeProperties properties;
    private final Clock clock;

    /** 가입할 수 없는 나이면 403 */
    public void check(LocalDate birthDate) {
        int age = Period.between(birthDate, LocalDate.now(clock.withZone(DAY_ZONE))).getYears();
        if (age < properties.min() || age > properties.max()) {
            throw new ForbiddenException(AuthErrorCode.SIGNUP_AGE_NOT_ALLOWED).messageArgs(properties.min(), properties.max());
        }
    }
}
