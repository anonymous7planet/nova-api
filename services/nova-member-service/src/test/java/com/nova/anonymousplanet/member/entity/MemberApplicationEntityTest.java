package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("승인 신청 규칙 (MemberApplicationEntity)")
class MemberApplicationEntityTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 12, 0);
    private static final LocalDate TODAY = NOW.toLocalDate();
    private static final long MANAGER = 10L;
    private static final long ADMIN = 20L;

    private static MemberApplicationEntity waiting() {
        return MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, null, TODAY);
    }

    private static void assertCode(Runnable action, MemberErrorCode code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(ConflictException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("심사 중에는 다시 신청할 수 없고, 바로 재신청 반려면 다음 차수로 신청한다")
    void retry() {
        MemberApplicationEntity first = waiting();
        assertCode(() -> MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, first, TODAY), MemberErrorCode.APPLICATION_OPEN_EXISTS);

        first.reject(RejectTypeCode.RETRY, "얼굴이 안 보임", MANAGER, NOW);
        MemberApplicationEntity second = MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, first, TODAY);

        assertThat(second.getAttemptNo()).isEqualTo(2);
        assertThat(first.getOpenKey()).isNull();
        assertThat(second.getOpenKey()).isEqualTo("1:SIGNUP");
    }

    @Test
    @DisplayName("30일 반려는 30일 뒤에만, 영구 반려는 다시 신청할 수 없다")
    void blocked() {
        MemberApplicationEntity days = waiting();
        days.reject(RejectTypeCode.DAYS30, "거짓 정보", ADMIN, NOW);
        assertCode(() -> MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, days, TODAY.plusDays(29)), MemberErrorCode.APPLICATION_REAPPLY_BLOCKED);
        assertThat(MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, days, TODAY.plusDays(30)).getAttemptNo()).isEqualTo(2);

        MemberApplicationEntity permanent = waiting();
        permanent.reject(RejectTypeCode.PERMANENT, "사진 도용", ADMIN, NOW);
        assertCode(() -> MemberApplicationEntity.apply(1L, ApplicationStageCode.SIGNUP, permanent, TODAY.plusYears(5)), MemberErrorCode.APPLICATION_REAPPLY_BLOCKED);
    }

    @Test
    @DisplayName("올린 반려는 회원에게 심사 중으로 보이고, 돌려보내면 다시 대기한다")
    void escalate() {
        MemberApplicationEntity application = waiting();
        application.escalate(RejectTypeCode.PERMANENT, "사진 도용", "확인 필요", MANAGER, NOW);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatusCode.ESCALATED);
        assertThat(application.getVisibleStatus()).isEqualTo(ApplicationStatusCode.WAITING);

        application.returnToManager("근거 부족", ADMIN, NOW);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatusCode.WAITING);
    }

    @Test
    @DisplayName("다른 관리자가 연 심사는 처리할 수 없고, 30분이 지나면 이어받는다")
    void lock() {
        MemberApplicationEntity application = waiting();
        assertThat(application.assign(MANAGER, NOW)).isTrue();

        assertThat(application.assign(ADMIN, NOW.plusMinutes(29))).isFalse();
        assertCode(() -> application.approve(ADMIN, NOW.plusMinutes(29)), MemberErrorCode.APPLICATION_LOCKED);
        application.approve(ADMIN, NOW.plusMinutes(30));
        assertCode(() -> application.approve(ADMIN, NOW.plusMinutes(30)), MemberErrorCode.APPLICATION_CLOSED);
    }

    @Test
    @DisplayName("이의는 영구 반려에 30일 안 한 번, 처음 결정하지 않은 관리자가 처리한다")
    void appeal() {
        MemberApplicationEntity application = waiting();
        application.reject(RejectTypeCode.PERMANENT, "사진 도용", ADMIN, NOW);
        assertCode(() -> application.appeal("본인 사진입니다", NOW.plusDays(31)), MemberErrorCode.APPEAL_NOT_ALLOWED);

        application.appeal("본인 사진입니다", NOW.plusDays(30));
        assertCode(() -> application.appeal("다시", NOW.plusDays(30)), MemberErrorCode.APPEAL_NOT_ALLOWED);
        assertCode(() -> application.decideAppeal(true, ADMIN, true, NOW), MemberErrorCode.APPEAL_SAME_DECIDER);

        application.decideAppeal(true, 30L, true, NOW);
        assertThat(application.getAppealStatus()).isEqualTo(AppealStatusCode.ACCEPTED);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatusCode.APPROVED);
    }
}
