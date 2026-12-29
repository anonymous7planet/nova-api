package com.nova.anonymousplanet.auth.signup.service;

import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.user.SignupDailyLimitException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.signup.dto.v1.SignupLimitDto;
import com.nova.anonymousplanet.auth.signup.entity.SignupLimitEntity;
import com.nova.anonymousplanet.auth.signup.repository.SignupLimitRepository;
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
    private final MemberAccountService accounts = mock(MemberAccountService.class);

    private SignupLimitService service(String now, String zone) {
        return new SignupLimitService(limits, accounts, Clock.fixed(Instant.parse(now), ZoneId.of(zone)));
    }

    private SignupLimitService service() {
        return service("2026-12-24T03:00:00Z", "Asia/Seoul");
    }

    private SignupLimitEntity limit(Integer male, Integer female, Integer daily) {
        SignupLimitEntity limit = SignupLimitEntity.of(male, female, daily);
        when(limits.findForUpdate()).thenReturn(Optional.of(limit));
        when(limits.findById(1L)).thenReturn(Optional.of(limit));
        return limit;
    }

    private void members(long male, long female, long today) {
        when(accounts.countMembers(MALE)).thenReturn(male);
        when(accounts.countMembers(FEMALE)).thenReturn(female);
        when(accounts.countSignupsSince(any())).thenReturn(today);
    }

    @Test
    @DisplayName("제한을 정하지 않았으면(처음 상태) 세지 않고 통과한다")
    void noLimit() {
        limit(null, null, null);

        assertThatCode(() -> service().checkAfterRegister(MALE)).doesNotThrowAnyException();
        assertThatCode(() -> service().checkOpen()).doesNotThrowAnyException();

        verifyNoInteractions(accounts);
    }

    @Test
    @DisplayName("정원 50명: 나까지 50명이면 가입되고, 51명째면 AUTH-409-05. 다른 성별에는 영향이 없다")
    void genderQuota() {
        limit(50, 50, null);

        members(50, 51, 0); // 방금 저장한 나를 포함한 수
        assertThatCode(() -> service().checkAfterRegister(MALE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service().checkAfterRegister(FEMALE)).isInstanceOf(SignupQuotaFullException.class);
    }

    @Test
    @DisplayName("인증 메일을 보내기 전: 한 성별이라도 자리가 있으면 통과하고, 모두 찼으면 AUTH-409-05")
    void openQuota() {
        limit(50, 50, null);

        members(49, 50, 0);
        assertThatCode(() -> service().checkOpen()).as("남성 자리가 있다").doesNotThrowAnyException();
        members(50, 50, 0);
        assertThatThrownBy(() -> service().checkOpen()).isInstanceOf(SignupQuotaFullException.class);
        limit(0, 50, null);
        members(0, 49, 0);
        assertThatCode(() -> service().checkOpen()).as("0명이면 그 성별만 받지 않는다").doesNotThrowAnyException();
    }

    @Test
    @DisplayName("하루 가입자 수가 차면 성별 자리가 있어도 AUTH-409-06")
    void dailyLimit() {
        limit(50, null, 20);

        members(0, 0, 20);
        assertThatCode(() -> service().checkAfterRegister(MALE)).as("나까지 20명").doesNotThrowAnyException();
        assertThatThrownBy(() -> service().checkOpen()).as("20명이 이미 찼다").isInstanceOf(SignupDailyLimitException.class);

        members(0, 0, 21);
        assertThatThrownBy(() -> service().checkAfterRegister(MALE)).isInstanceOf(SignupDailyLimitException.class);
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
        limit(null, null, 20);

        service(now, zone).checkAfterRegister(MALE);

        verify(accounts).countSignupsSince(since);
    }

    @Test
    @DisplayName("가입 가능 여부: 성별마다 알려 주고, 하루가 차면 모두 false")
    void availability() {
        limit(50, 50, 20);

        members(50, 10, 5);
        assertThat(service().getAvailability()).isEqualTo(new SignupLimitDto.AvailabilityResponse(false, true, true));

        members(10, 10, 20);
        assertThat(service().getAvailability()).isEqualTo(new SignupLimitDto.AvailabilityResponse(false, false, false));
    }

    @Test
    @DisplayName("관리자가 제한을 통째로 바꾸고, 지금 인원과 함께 돌려받는다")
    void update() {
        SignupLimitEntity limit = limit(50, 50, 20);
        members(32, 41, 7);

        SignupLimitDto.LimitResponse response = service().updateLimit(operator(com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN), new SignupLimitDto.UpdateRequest(100, 40, null));

        assertThat(response).isEqualTo(new SignupLimitDto.LimitResponse(100, 40, null, 32, 41, 7));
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
                new SignupLimitDto.UpdateRequest(1, 1, 1)))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
        org.mockito.Mockito.verifyNoInteractions(limits);
    }

    @Test
    @DisplayName("제한 줄이 없으면 조용히 통과시키지 않고 오류로 알린다")
    void missingRow() {
        when(limits.findForUpdate()).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().checkAfterRegister(MALE)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("처음에는 꺼져 있고, 관리자 이상만 켜고 끈다")
    void approvalSetting() {
        limit(null, null, null);
        SignupLimitService service = service();
        assertThat(service.isApprovalRequired()).isFalse();
        assertThatThrownBy(() -> service.changeApprovalRequired(operator(UserRoleCode.MANAGER), true)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeApprovalRequired(null, true)).isInstanceOf(ForbiddenException.class);
        assertThat(service.isApprovalRequired()).isFalse();

        assertThat(service.changeApprovalRequired(operator(UserRoleCode.ADMIN), true).required()).isTrue();
        assertThat(service.isApprovalRequired()).isTrue();
        assertThat(service.changeApprovalRequired(operator(UserRoleCode.SYSTEM), false).required()).isFalse();
        assertThat(service.isApprovalRequired()).isFalse();
    }
}
