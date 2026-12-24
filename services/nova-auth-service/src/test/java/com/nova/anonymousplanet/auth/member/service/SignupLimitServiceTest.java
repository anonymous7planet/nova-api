package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.user.SignupDailyLimitException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.member.dto.v1.SignupLimitDto;
import com.nova.anonymousplanet.auth.member.entity.SignupLimitEntity;
import com.nova.anonymousplanet.auth.member.repository.SignupLimitRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static com.nova.anonymousplanet.core.constant.GenderCode.FEMALE;
import static com.nova.anonymousplanet.core.constant.GenderCode.MALE;
import static com.nova.anonymousplanet.core.constant.GenderCode.OTHER;
import static com.nova.anonymousplanet.core.constant.UserStatusCode.WITHDRAWN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 가입 인원 제한: 성별 정원과 하루 가입자 수, 제한 없음, 한국 시간 기준 하루 */
class SignupLimitServiceTest {

    private final SignupLimitRepository limits = mock(SignupLimitRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);

    private SignupLimitService service(String now, String zone) {
        return new SignupLimitService(limits, profiles, Clock.fixed(Instant.parse(now), ZoneId.of(zone)));
    }

    private SignupLimitService service() {
        return service("2026-12-24T03:00:00Z", "Asia/Seoul");
    }

    private SignupLimitEntity limit(Integer male, Integer female, Integer other, Integer daily) {
        SignupLimitEntity limit = SignupLimitEntity.of(male, female, other, daily);
        when(limits.findForUpdate()).thenReturn(Optional.of(limit));
        when(limits.findById(1L)).thenReturn(Optional.of(limit));
        return limit;
    }

    private void members(long male, long female, long other, long today) {
        when(profiles.countByGenderAndUserStatusNot(MALE, WITHDRAWN)).thenReturn(male);
        when(profiles.countByGenderAndUserStatusNot(FEMALE, WITHDRAWN)).thenReturn(female);
        when(profiles.countByGenderAndUserStatusNot(OTHER, WITHDRAWN)).thenReturn(other);
        when(profiles.countSignupsSince(any())).thenReturn(today);
    }

    @Test
    @DisplayName("제한을 정하지 않았으면(처음 상태) 세지 않고 통과한다")
    void noLimit() {
        limit(null, null, null, null);

        assertThatCode(() -> service().checkForSignup(MALE)).doesNotThrowAnyException();
        assertThatCode(() -> service().checkOpen()).doesNotThrowAnyException();

        verifyNoInteractions(profiles);
    }

    @Test
    @DisplayName("정원 50명: 49명이면 가입되고, 50명이면 AUTH-409-05. 다른 성별에는 영향이 없다")
    void genderQuota() {
        limit(50, 50, 0, null);

        members(49, 50, 0, 0);
        assertThatCode(() -> service().checkForSignup(MALE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service().checkForSignup(FEMALE)).isInstanceOf(SignupQuotaFullException.class);
        assertThatThrownBy(() -> service().checkForSignup(OTHER)).as("0명이면 받지 않음").isInstanceOf(SignupQuotaFullException.class);
        assertThatCode(() -> service().checkOpen()).as("남성 자리가 있으므로 인증 메일은 보낸다").doesNotThrowAnyException();

        members(50, 50, 0, 0);
        assertThatThrownBy(() -> service().checkForSignup(MALE)).isInstanceOf(SignupQuotaFullException.class);
        assertThatThrownBy(() -> service().checkOpen()).isInstanceOf(SignupQuotaFullException.class);
    }

    @Test
    @DisplayName("하루 가입자 수가 차면 성별 자리가 있어도 AUTH-409-06")
    void dailyLimit() {
        limit(50, null, null, 20);

        members(0, 0, 0, 19);
        assertThatCode(() -> service().checkForSignup(MALE)).doesNotThrowAnyException();

        members(0, 0, 0, 20);
        assertThatThrownBy(() -> service().checkForSignup(MALE)).isInstanceOf(SignupDailyLimitException.class);
        assertThatThrownBy(() -> service().checkOpen()).isInstanceOf(SignupDailyLimitException.class);
    }

    @ParameterizedTest(name = "지금 {0}, 서버 시간대 {1} → {2} 부터 센다")
    @CsvSource({
            "2026-12-24T14:59:59Z, Asia/Seoul, 2026-12-24T00:00",
            "2026-12-24T15:00:00Z, Asia/Seoul, 2026-12-25T00:00",
            "2026-12-24T14:59:59Z, UTC, 2026-12-23T15:00",
            "2026-12-24T15:00:00Z, UTC, 2026-12-24T15:00"
    })
    @DisplayName("하루는 서버 시간대와 관계없이 한국 시간 0시에 시작한다")
    void dayStartsAtKoreanMidnight(String now, String zone, LocalDateTime since) {
        limit(null, null, null, 20);

        service(now, zone).checkForSignup(MALE);

        verify(profiles).countSignupsSince(since);
    }

    @Test
    @DisplayName("가입 가능 여부: 성별마다 알려 주고, 하루가 차면 모두 false")
    void availability() {
        limit(50, 50, null, 20);

        members(50, 10, 3, 5);
        assertThat(service().getAvailability()).isEqualTo(new SignupLimitDto.AvailabilityResponse(false, true, true, true));

        members(10, 10, 3, 20);
        assertThat(service().getAvailability()).isEqualTo(new SignupLimitDto.AvailabilityResponse(false, false, false, false));
    }

    @Test
    @DisplayName("관리자가 제한을 통째로 바꾸고, 지금 인원과 함께 돌려받는다")
    void update() {
        SignupLimitEntity limit = limit(50, 50, 0, 20);
        members(32, 41, 1, 7);

        SignupLimitDto.LimitResponse response = service().updateLimit(operator(com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN), new SignupLimitDto.UpdateRequest(100, 40, null, null));

        assertThat(response).isEqualTo(new SignupLimitDto.LimitResponse(100, 40, null, null, 32, 41, 1, 7));
        assertThat(limit.getMaxMale()).isEqualTo(100);
        assertThat(limit.getMaxDaily()).as("보내지 않은 항목은 제한 없음").isNull();
    }

    private static com.nova.anonymousplanet.security.context.UserInfo operator(com.nova.anonymousplanet.core.constant.UserRoleCode role) {
        return new com.nova.anonymousplanet.security.context.UserInfo(1L, "admin-uuid", role, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("매니저는 제한을 바꿀 수 없다 (403)")
    void managerCannotUpdate() {
        assertThatThrownBy(() -> service().updateLimit(operator(com.nova.anonymousplanet.core.constant.UserRoleCode.MANAGER),
                new SignupLimitDto.UpdateRequest(1, 1, 1, 1)))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
        org.mockito.Mockito.verifyNoInteractions(limits);
    }

    @Test
    @DisplayName("제한 줄이 없으면 조용히 통과시키지 않고 오류로 알린다")
    void missingRow() {
        when(limits.findForUpdate()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().checkForSignup(MALE)).isInstanceOf(IllegalStateException.class);
    }
}
