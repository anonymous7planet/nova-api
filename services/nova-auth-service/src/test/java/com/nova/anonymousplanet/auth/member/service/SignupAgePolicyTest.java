package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.configuration.SignupAgeProperties;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SignupAgePolicyTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 나이 경계 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SignupAgePolicyTest {

    /** 한국 시간으로는 12월 25일 0시 30분 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T15:30:00Z"), ZoneOffset.UTC);

    @ParameterizedTest
    @CsvSource({"2007-12-25, true", "2007-12-26, false", "1976-12-26, true", "1976-12-25, false", "2011-01-01, false", "1990-01-01, true"})
    @DisplayName("한국 날짜로 19번째 생일부터 가입할 수 있고, 50번째 생일부터 가입할 수 없다")
    void boundary(LocalDate birthDate, boolean allowed) {
        SignupAgePolicy policy = new SignupAgePolicy(new SignupAgeProperties(19, 49), CLOCK);
        if (allowed) {
            assertThatCode(() -> policy.check(birthDate)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> policy.check(birthDate)).isInstanceOf(ForbiddenException.class)
                    .extracting("errorCode").isEqualTo(AuthErrorCode.SIGNUP_AGE_NOT_ALLOWED);
        }
    }

    @ParameterizedTest
    @CsvSource({"18, 49", "15, 49", "30, 29"})
    @DisplayName("미성년자를 허용하거나 순서가 거꾸로인 설정이면 서버가 시작되지 않는다")
    void invalidSetting(int min, int max) {
        assertThatThrownBy(() -> new SignupAgeProperties(min, max)).isInstanceOf(IllegalArgumentException.class);
    }
}
