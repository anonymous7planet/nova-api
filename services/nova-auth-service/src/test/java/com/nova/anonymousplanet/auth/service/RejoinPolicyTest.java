package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.WithdrawalProperties;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.RejoinRestrictedException;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.time.Clock;
import java.time.Period;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : RejoinPolicyTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 재가입 정책 테스트: 기간을 정하지 않으면 막고, 정하면 기간이 지난 뒤에만 허용
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class RejoinPolicyTest {

    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-22T00:00:00Z"), ZoneOffset.UTC);

    private static UserEntity withdrawnAt(LocalDateTime at) {
        UserEntity user = UserEntity.createUser("uuid", "e", "p", null, "pw", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        if (at != null) {
            user.withdraw(at);
        }
        return user;
    }

    @Test
    @DisplayName("기간을 정하지 않으면(기본) 오래전에 탈퇴했어도 막는다 (403, AUTH-403-01)")
    void blockedByDefault() {
        RejoinPolicy policy = new RejoinPolicy(new WithdrawalProperties(null, null), NOW);

        assertThatThrownBy(() -> policy.checkCanRejoin(withdrawnAt(LocalDateTime.of(2000, 1, 1, 0, 0))))
                .isInstanceOfSatisfying(RejoinRestrictedException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.REJOIN_RESTRICTED));
    }

    @Test
    @DisplayName("기간을 정하면 그 기간이 지난 뒤에만 허용한다 (딱 그 시각부터 허용)")
    void allowedAfterPeriod() {
        RejoinPolicy policy = new RejoinPolicy(new WithdrawalProperties(Period.ofDays(30), null), NOW);

        assertThatThrownBy(() -> policy.checkCanRejoin(withdrawnAt(LocalDateTime.of(2026, 11, 23, 0, 0, 1))))
                .isInstanceOfSatisfying(RejoinRestrictedException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.REJOIN_RESTRICTED_UNTIL);
                    assertThat(e.getMessageArgs()).containsExactly("2026-12-23 00:00");
                });
        assertThatCode(() -> policy.checkCanRejoin(withdrawnAt(LocalDateTime.of(2026, 11, 22, 0, 0)))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("가입 영구 반려 계정은 기간이 지나도 막고, 해시를 풀지 않는다")
    void signupBlocked() {
        RejoinPolicy policy = new RejoinPolicy(new WithdrawalProperties(Period.ofDays(30), null), NOW);
        UserEntity user = withdrawnAt(LocalDateTime.of(2000, 1, 1, 0, 0));
        user.changeSignupBlock(true);

        assertThatThrownBy(() -> policy.checkCanRejoin(user)).isInstanceOf(RejoinRestrictedException.class);
        user.releaseIdentity();
        assertThat(user.isIdentityReleased()).isFalse();
    }

    @Test
    @DisplayName("탈퇴 일시가 없으면 막는다")
    void noWithdrawnAt() {
        RejoinPolicy policy = new RejoinPolicy(new WithdrawalProperties(Period.ofDays(1), null), NOW);

        assertThatThrownBy(() -> policy.checkCanRejoin(withdrawnAt(null))).isInstanceOf(RejoinRestrictedException.class);
    }

    @Test
    @DisplayName("설정: 비우면 막기, 30d 처럼 쓰면 기간, 0 이하는 시작 때 거부")
    void properties() {
        assertThat(new Binder(new MapConfigurationPropertySource(Map.of())).bindOrCreate("nova.auth.withdrawal", WithdrawalProperties.class).rejoinAfter())
                .isNull();
        assertThat(new Binder(new MapConfigurationPropertySource(Map.of("nova.auth.withdrawal.rejoin-after", "30d")))
                .bindOrCreate("nova.auth.withdrawal", WithdrawalProperties.class).rejoinAfter())
                .isEqualTo(Period.ofDays(30));
        assertThat(new Binder(new MapConfigurationPropertySource(Map.of("nova.auth.withdrawal.rejoin-after", "6m")))
                .bindOrCreate("nova.auth.withdrawal", WithdrawalProperties.class).rejoinAfter())
                .as("m 은 분이 아니라 개월").isEqualTo(Period.ofMonths(6));
        assertThatThrownBy(() -> new WithdrawalProperties(Period.ZERO, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("설정: 개인정보 삭제 기간은 비우면 없고, 6m 은 6개월이며, 30일보다 짧으면 시작 때 거부")
    void purgeAfter() {
        assertThat(new Binder(new MapConfigurationPropertySource(Map.of("nova.auth.withdrawal.purge-after", "6m")))
                .bindOrCreate("nova.auth.withdrawal", WithdrawalProperties.class).purgeAfter())
                .isEqualTo(Period.ofMonths(6));
        assertThat(new WithdrawalProperties(null, null).purgeAfter()).isNull();
        assertThatCode(() -> new WithdrawalProperties(null, Period.ofDays(30))).doesNotThrowAnyException();
        assertThatThrownBy(() -> new WithdrawalProperties(null, Period.ofDays(29))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new WithdrawalProperties(null, Period.ofMonths(-6))).isInstanceOf(IllegalArgumentException.class);
    }
}
