package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.support.FakeAccountClient;
import com.nova.anonymousplanet.member.support.FakeAccount;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.entity.UserReportEntity;
import com.nova.anonymousplanet.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : UserSanctionServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 점수별 제재, 취소하면 되돌리기, 영구 정지 결정
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class UserSanctionServiceTest {

    private final FakeAccountClient accounts = new FakeAccountClient(Clock.systemUTC());
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);
    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);
    private static final UserInfo SUPER = operator(UserRoleCode.SYSTEM);

    private final UserSanctionRepository sanctions = mock(UserSanctionRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final UserSanctionService service = new UserSanctionService(mock(MemberNameService.class), sanctions,
            accounts, mock(UserProfileRepository.class), notifications, Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
    private final List<UserSanctionEntity> saved = new ArrayList<>();
    private FakeAccount member;

    @BeforeEach
    void setUp() {
        member = accounts.add(new FakeAccount(2L, "member"));
        when(sanctions.save(any())).thenAnswer(call -> {
            UserSanctionEntity sanction = call.getArgument(0);
            ReflectionTestUtils.setField(sanction, "id", saved.size() + 1L);
            saved.add(sanction);
            return sanction;
        });
        when(sanctions.findUserId(anyLong())).thenReturn(Optional.of(2L));
        when(sanctions.findById(anyLong())).thenAnswer(call -> saved.stream().filter(s -> s.getId().equals(call.getArgument(0))).findFirst());
        when(sanctions.findByUserIdAndCancelledAtIsNullOrderByIdAsc(2L)).thenAnswer(call -> saved.stream().filter(s -> !s.isCancelled()).toList());
        when(sanctions.sumPoints(eq(2L), any())).thenAnswer(call -> saved.stream()
                .filter(s -> !s.isCancelled() && s.getStartedAt().isAfter(call.getArgument(1))).mapToLong(UserSanctionEntity::getPoints).sum());
        when(sanctions.findRow(anyLong())).thenReturn(Optional.of(new UserSanctionRepository.Row(1L, "member", null, 1L, ReportReasonCode.ABUSE, 1, 1,
                SanctionTypeCode.WARNING, NOW, null, null, null, null, com.nova.anonymousplanet.core.constant.YesNoCode.NO)));
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(8L, "admin", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private UserSanctionEntity apply(ReportReasonCode violation, int points) {
        UserReportEntity report = UserReportEntity.create(1L, 2L, violation, null);
        report.review(violation, points, null, "근거", 9L, NOW);
        service.apply(report);
        return saved.getLast();
    }

    private UserSanctionEntity applySerious() {
        UserReportEntity report = UserReportEntity.create(1L, 2L, ReportReasonCode.THREAT, null);
        report.review(ReportReasonCode.THREAT, 3, null, "근거", 9L, NOW);
        service.apply(report, true);
        return saved.getLast();
    }

    @Test
    @DisplayName("심각한 위반은 첫 신고라도 바로 기간 없이 정지하고 최고관리자만 결정·취소한다")
    void serious() {
        UserSanctionEntity sanction = applySerious();
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.PERMANENT_REVIEW);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getSuspendedUntil()).isNull();
        assertThatThrownBy(() -> service.cancel(ADMIN, 1L, "사유")).isInstanceOf(ForbiddenException.class);

        service.decidePermanent(SUPER, 1L, true);
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.PERMANENT);
        assertThat(accounts.signupBlocked).hasSize(1);
    }

    @Test
    @DisplayName("심각한 위반이 아니라고 결정하면 점수에 맞는 제재로 바뀌고 정지가 풀린다")
    void dismissSerious() {
        UserSanctionEntity sanction = applySerious();
        service.decidePermanent(SUPER, 1L, false);
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.SUSPENSION);
        assertThat(sanction.getEndsAt()).isEqualTo(NOW.plusDays(15));
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(15));
    }

    @Test
    @DisplayName("심각한 위반 제재를 최고관리자가 취소하면 정지가 풀린다")
    void cancelSerious() {
        applySerious();
        service.cancel(SUPER, 1L, "사유");
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    private static void assertError(ThrowingCallable call, MemberErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @ParameterizedTest
    @CsvSource({"1, WARNING, 0", "2, WARNING, 0", "3, SUSPENSION, 15", "5, SUSPENSION, 15", "6, SUSPENSION, 30", "9, SUSPENSION, 30", "10, PERMANENT_REVIEW, 30"})
    @DisplayName("합계 점수에 따른 제재 기준")
    void policy(int total, SanctionTypeCode type, int days) {
        assertThat(SanctionPolicy.of(total)).isEqualTo(new SanctionPolicy(type, days));
    }

    @Test
    @DisplayName("1점 위반은 두 번까지 경고이고, 세 번째에 15일 정지하고 로그아웃한다")
    void threeStrikes() {
        assertThat(apply(ReportReasonCode.ABUSE, 1).getType()).isEqualTo(SanctionTypeCode.WARNING);
        assertThat(apply(ReportReasonCode.SPAM, 1).getEndsAt()).isNull();
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(accounts.loggedOut).isEmpty();

        assertThat(apply(ReportReasonCode.ABUSE, 1).getTotalPoints()).isEqualTo(3);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(15));
        assertThat(member.getSuspendedReason()).isEqualTo("욕설·비속어");
        assertThat(accounts.loggedOut).contains("member");
    }

    @Test
    @DisplayName("점수는 한꺼번에 사라지지 않고, 점수마다 받은 날부터 2년이 지나면 사라진다")
    void pointsExpireOneByOne() {
        ReflectionTestUtils.setField(apply(ReportReasonCode.THREAT, 3), "startedAt", NOW.minusYears(2)); // 딱 2년: 사라짐
        ReflectionTestUtils.setField(apply(ReportReasonCode.FAKE_PROFILE, 2), "startedAt", NOW.minusYears(2).plusSeconds(1)); // 1초 남음
        assertThat(service.currentPoints(2L)).isEqualTo(2);
        assertThat(apply(ReportReasonCode.ABUSE, 1).getTotalPoints()).isEqualTo(3);
    }

    @Test
    @DisplayName("관리자가 기간 없이 정지한 회원과 더 길게 정지한 회원, 탈퇴한 회원의 상태는 바꾸지 않는다")
    void keepsStrongerState() {
        member.suspend("긴급", NOW.minusDays(1));
        apply(ReportReasonCode.THREAT, 3);
        assertThat(member.getSuspendedUntil()).isNull();
        assertThat(member.getSuspendedReason()).isEqualTo("긴급");

        member.suspendUntil("이전", NOW, NOW.plusDays(60));
        apply(ReportReasonCode.THREAT, 3);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(60));

        member.withdraw(NOW);
        apply(ReportReasonCode.THREAT, 3);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
        assertThat(accounts.loggedOut).isEmpty();
    }

    @Test
    @DisplayName("앞선 경고를 취소하면 뒤의 정지도 합계에 맞춰 경고로 바뀌고 정지가 풀린다")
    void cancelRecalculates() {
        apply(ReportReasonCode.ABUSE, 1);
        apply(ReportReasonCode.ABUSE, 1);
        UserSanctionEntity suspension = apply(ReportReasonCode.ABUSE, 1);

        service.cancel(ADMIN, 1L, " 잘못 판단함 ");

        assertThat(saved.getFirst().getCancelReason()).isEqualTo("잘못 판단함");
        assertThat(suspension.getType()).isEqualTo(SanctionTypeCode.WARNING);
        assertThat(suspension.getTotalPoints()).isEqualTo(2);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertError(() -> service.cancel(ADMIN, 1L, "다시"), MemberErrorCode.SANCTION_NOT_CHANGEABLE);
    }

    @Test
    @DisplayName("취소해도 다른 정지가 남아 있으면 그 종료일로 줄인다")
    void cancelShortens() {
        apply(ReportReasonCode.THREAT, 3);
        apply(ReportReasonCode.SEXUAL_HARASSMENT, 3);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(30));

        service.cancel(ADMIN, 2L, "사유");

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(15));
        assertThat(member.getSuspendedReason()).isEqualTo("위협");
    }

    @Test
    @DisplayName("관리자가 따로 건 기간 없는 정지는 제재를 취소해도 풀리지 않는다")
    void cancelKeepsManualSuspension() {
        apply(ReportReasonCode.THREAT, 3);
        member.suspend("긴급", NOW);
        service.cancel(ADMIN, 1L, "사유");
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
    }

    @Test
    @DisplayName("10점이면 30일 정지하고 최고관리자가 결정하며, 영구 정지는 최고관리자만 취소한다")
    void permanent() {
        assertError(() -> service.decidePermanent(SUPER, 1L, true), MemberErrorCode.SANCTION_NOT_FOUND);
        UserSanctionEntity sanction = apply(ReportReasonCode.OTHER, 10);
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.PERMANENT_REVIEW);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(30));
        assertThatThrownBy(() -> service.decidePermanent(ADMIN, 1L, true)).isInstanceOf(ForbiddenException.class);

        service.decidePermanent(SUPER, 1L, true);
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.PERMANENT);
        assertThat(member.getSuspendedUntil()).as("기간 없음").isNull();
        assertThat(accounts.signupBlocked).as("영구 정지는 재가입도 막는다").hasSize(1);
        assertError(() -> service.decidePermanent(SUPER, 1L, false), MemberErrorCode.SANCTION_NOT_CHANGEABLE);

        assertThatThrownBy(() -> service.cancel(ADMIN, 1L, "사유")).isInstanceOf(ForbiddenException.class);
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        service.cancel(SUPER, 1L, "사유");
        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(accounts.signupBlocked).isEmpty();
    }

    @Test
    @DisplayName("영구 정지하지 않기로 하면 30일 정지로 남는다")
    void notPermanent() {
        UserSanctionEntity sanction = apply(ReportReasonCode.OTHER, 10);
        service.decidePermanent(SUPER, 1L, false);
        assertThat(sanction.getType()).isEqualTo(SanctionTypeCode.SUSPENSION);
        assertThat(member.getSuspendedUntil()).isEqualTo(NOW.plusDays(30));
    }

    @Test
    @DisplayName("영구 정지한 회원은 최고관리자만 풀 수 있고, 매니저는 제재를 취소할 수 없다")
    void permissions() {
        service.checkResumable(ADMIN, "member");
        when(sanctions.existsActive("member", SanctionTypeCode.PERMANENT)).thenReturn(true);
        assertThatThrownBy(() -> service.checkResumable(ADMIN, "member")).isInstanceOf(ForbiddenException.class);
        service.checkResumable(SUPER, "member");
        assertThatThrownBy(() -> service.cancel(operator(UserRoleCode.MANAGER), 1L, "사유")).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("회원에게는 영구 정지 검토 중이라는 것을 정지로만 보여 준다")
    void mySanctions() {
        apply(ReportReasonCode.ABUSE, 1);
        apply(ReportReasonCode.OTHER, 10);
        assertThat(service.getMySanctions(2L).currentPoints()).isEqualTo(11);
        assertThat(service.getMySanctions(2L).sanctions()).extracting(s -> s.type())
                .containsExactly(SanctionTypeCode.SUSPENSION, SanctionTypeCode.WARNING);
    }
}
