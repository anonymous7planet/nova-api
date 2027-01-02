package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.member.entity.UserReportEntity;
import com.nova.anonymousplanet.member.repository.UserReportRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : UserReportServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class UserReportServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T10:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo ADMIN = new UserInfo(8L, "admin", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "10.0.0.1");
    private static final UserInfo MANAGER = new UserInfo(9L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");

    private final UserReportRepository reports = mock(UserReportRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final AccountInternalClient accounts = mock(AccountInternalClient.class);
    private final UserReportFileService files = mock(UserReportFileService.class);
    private final UserReportMessageService chats = mock(UserReportMessageService.class);
    private final UserSanctionService sanctions = mock(UserSanctionService.class);
    private final FriendService friends = mock(FriendService.class);
    private final UserReportService service = new UserReportService(mock(MemberNameService.class), reports, profiles, accounts, files, chats, sanctions, friends, CLOCK);

    @BeforeEach
    void setUp() {
        when(accounts.getLoginIds(any())).thenReturn(new com.nova.anonymousplanet.client.account.AccountInternalDto.Names(java.util.Map.of()));
        when(reports.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        user(1L, "me", UserStatusCode.NORMAL);
        user(2L, "target", UserStatusCode.NORMAL);
    }

    private void user(Long id, String uuid, UserStatusCode status) {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(id);
        when(profile.getAccountStatus()).thenReturn(status);
        when(profiles.existsById(id)).thenReturn(true);
        when(profiles.findByUserUuid(uuid)).thenReturn(Optional.of(profile));
    }

    private static ReportDto.CreateRequest request(String target, ReportReasonCode reason, String description) {
        return new ReportDto.CreateRequest(target, reason, description, null);
    }

    @Test
    @DisplayName("신고하면 채팅방을 닫은 뒤에 최근 대화를 증거로 저장한다")
    void savesChat() {
        service.report(1L, request("target", ReportReasonCode.ABUSE, null), null);
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(friends, chats);
        order.verify(friends).separate(1L, 2L);
        order.verify(chats).saveRecent(any(), org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq(2L));
    }

    private static void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @Test
    @DisplayName("신고하면 접수 상태로 저장하고 상대의 누적 신고 횟수를 늘린다")
    void report() {
        service.report(1L, request("target", ReportReasonCode.OTHER, "  이상한 행동  "), List.of());
        ArgumentCaptor<UserReportEntity> saved = ArgumentCaptor.forClass(UserReportEntity.class);
        verify(reports).saveAndFlush(saved.capture());
        assertThat(saved.getValue()).satisfies(report -> {
            assertThat(report.getStatus()).isEqualTo(ReportStatusCode.RECEIVED);
            assertThat(report.getDescription()).isEqualTo("이상한 행동");
            assertThat(report.getOpenKey()).isEqualTo("1:2");
        });
        verify(files).check(List.of());
        verify(files).save(any(), any());
        verify(accounts).increaseReportCount(2L);
        verify(friends).separate(1L, 2L);
    }

    @Test
    @DisplayName("본인 신고와, 기타 사유인데 내용이 없는 신고는 400")
    void invalidReport() {
        assertError(() -> service.report(1L, request("me", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.SELF_REPORT);
        assertError(() -> service.report(1L, request("target", ReportReasonCode.OTHER, " "), List.of()), MemberErrorCode.REPORT_DESCRIPTION_REQUIRED);
        verify(reports, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @CsvSource({"WITHDRAWN", "PENDING"})
    @DisplayName("탈퇴한 회원, 승인 전 회원, 프로필이 없는 관리자 계정, 없는 회원은 404")
    void targetNotFound(UserStatusCode status) {
        user(3L, "other", status);
        assertError(() -> service.report(1L, request("other", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.MEMBER_NOT_FOUND);
        assertError(() -> service.report(1L, request("none", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("첨부 파일이 잘못되면 신고도 저장하지 않는다")
    void invalidFile() {
        when(files.check(any())).thenThrow(new com.nova.anonymousplanet.core.exception.category.BadRequestException(MemberErrorCode.REPORT_FILE_COUNT));
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.REPORT_FILE_COUNT);
        verify(reports, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("관리자 계정은 신고할 수 없다")
    void adminCannotReport() {
        assertThatThrownBy(() -> service.report(4L, request("target", ReportReasonCode.SPAM, null), List.of()))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
    }

    @Test
    @DisplayName("처리 전 신고가 있거나 동시에 먼저 저장되면 409 이고 횟수를 늘리지 않는다")
    void duplicate() {
        when(reports.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.REPORT_ALREADY_RECEIVED);
        when(reports.existsByOpenKey("1:2")).thenReturn(true);
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), MemberErrorCode.REPORT_ALREADY_RECEIVED);
        verify(accounts, never()).increaseReportCount(any());
    }

    private UserReportEntity received(ReportReasonCode reason) {
        UserReportEntity report = UserReportEntity.create(1L, 2L, reason, null);
        org.springframework.test.util.ReflectionTestUtils.setField(report, "id", 5L);
        when(reports.findForHandling(5L)).thenReturn(Optional.of(report));
        when(reports.findRow(5L)).thenReturn(Optional.of(new UserReportRepository.Row(5L, ReportStatusCode.RECEIVED, reason, null, null, null, "확인함", 9L,
                "target", "상대", UserStatusCode.NORMAL, 1, "me", "나", UserStatusCode.NORMAL, 0, 2L, null, null, null, null, null, null, null, com.nova.anonymousplanet.member.constant.ReportSourceCode.FRIEND)));
        return report;
    }

    private static ReportDto.HandleRequest accept(ReportReasonCode violation, Integer points, Long sameIncident) {
        return new ReportDto.HandleRequest(true, " 확인함 ", violation, points, sameIncident, null);
    }

    @Test
    @DisplayName("1차 기각: 이유와 검토한 사람을 남기고 끝나며, 다시 신고할 수 있다")
    void reject() {
        UserReportEntity report = received(ReportReasonCode.ABUSE);
        service.handle(MANAGER, 5L, new ReportDto.HandleRequest(false, " 확인함 ", null, null, null, null));
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.REJECTED);
        assertThat(report.getHandledMemo()).isEqualTo("확인함");
        assertThat(report.getHandledBy()).isEqualTo(9L);
        assertThat(report.getHandledAt()).isEqualTo(LocalDateTime.of(2026, 12, 24, 10, 0));
        assertThat(report.getOpenKey()).isNull();
        assertError(() -> service.handle(MANAGER, 5L, accept(ReportReasonCode.ABUSE, null, null)), MemberErrorCode.REPORT_ALREADY_HANDLED);
        assertError(() -> service.confirm(ADMIN, 5L, new ReportDto.ConfirmRequest(true, "확인", null)), MemberErrorCode.REPORT_ALREADY_HANDLED);
        verify(sanctions, never()).apply(any(), anyBoolean());
    }

    @ParameterizedTest
    @CsvSource({"SPAM, , 1", "ABUSE, 3, 1", "FAKE_PROFILE, , 2", "THREAT, , 3", "SEXUAL_HARASSMENT, , 3", "MONEY_SCAM, , 3", "SOLICITATION, , 2", "OTHER, 2, 2"})
    @DisplayName("1차 인정: 신고 사유가 아니라 검토자가 정한 위반 항목으로 점수를 정하고, 아직 제재하지 않는다")
    void review(ReportReasonCode violation, Integer points, int expected) {
        UserReportEntity report = received(ReportReasonCode.SPAM);
        service.handle(MANAGER, 5L, accept(violation, points, null));
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.REVIEWED);
        assertThat(report.getViolationCode()).isEqualTo(violation);
        assertThat(report.getViolationPoints()).isEqualTo(expected);
        assertThat(report.getOpenKey()).as("끝날 때까지 다시 신고할 수 없다").isNotNull();
        verify(sanctions, never()).apply(any(), anyBoolean());
        assertError(() -> service.handle(MANAGER, 5L, accept(violation, points, null)), MemberErrorCode.REPORT_ALREADY_HANDLED);
    }

    @Test
    @DisplayName("1차 인정에는 위반 항목이 필요하고, 기타 위반은 점수도 필요하다")
    void reviewRequires() {
        UserReportEntity report = received(ReportReasonCode.SPAM);
        assertError(() -> service.handle(MANAGER, 5L, accept(null, null, null)), MemberErrorCode.REPORT_VIOLATION_REQUIRED);
        assertError(() -> service.handle(MANAGER, 5L, accept(ReportReasonCode.OTHER, null, null)), MemberErrorCode.REPORT_POINTS_REQUIRED);
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.RECEIVED);
    }

    @Test
    @DisplayName("같은 사건: 같은 회원의 확정된 신고만 묶을 수 있고, 확정해도 점수를 더하지 않는다")
    void sameIncident() {
        UserReportEntity report = received(ReportReasonCode.SPAM);
        UserReportEntity open = UserReportEntity.create(3L, 2L, ReportReasonCode.SPAM, null);
        UserReportEntity otherMember = confirmed(UserReportEntity.create(3L, 7L, ReportReasonCode.SPAM, null), null);
        UserReportEntity linked = confirmed(UserReportEntity.create(3L, 2L, ReportReasonCode.SPAM, null), 1L);
        UserReportEntity valid = confirmed(UserReportEntity.create(3L, 2L, ReportReasonCode.SPAM, null), null);
        for (UserReportEntity invalid : List.of(open, otherMember, linked)) {
            when(reports.findById(4L)).thenReturn(Optional.of(invalid));
            assertError(() -> service.handle(MANAGER, 5L, accept(ReportReasonCode.SPAM, null, 4L)), MemberErrorCode.SAME_INCIDENT_INVALID);
        }
        when(reports.findById(4L)).thenReturn(Optional.of(valid));
        service.handle(MANAGER, 5L, accept(ReportReasonCode.SPAM, null, 4L));
        service.confirm(ADMIN, 5L, new ReportDto.ConfirmRequest(true, "확인", null));
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.ACCEPTED);
        assertThat(report.getViolationPoints()).isZero();
        verify(sanctions, never()).apply(any(), anyBoolean());
    }

    private static UserReportEntity confirmed(UserReportEntity report, Long sameIncident) {
        report.review(ReportReasonCode.SPAM, 1, sameIncident, "근거", 9L, LocalDateTime.now(CLOCK));
        report.confirm(true, "확인", 8L, LocalDateTime.now(CLOCK));
        return report;
    }

    @Test
    @DisplayName("2차 확인: 1차 검토한 사람과 매니저는 할 수 없고, 다른 관리자가 확정하면 제재한다")
    void confirm() {
        UserReportEntity report = received(ReportReasonCode.ABUSE);
        ReportDto.ConfirmRequest approve = new ReportDto.ConfirmRequest(true, " 증거 확인 ", null);
        assertError(() -> service.confirm(ADMIN, 5L, approve), MemberErrorCode.REPORT_NOT_REVIEWED);
        UserInfo sameAdmin = new UserInfo(9L, "admin2", UserRoleCode.SYSTEM, UserStatusCode.NORMAL, "10.0.0.1");
        service.handle(sameAdmin, 5L, accept(ReportReasonCode.ABUSE, null, null));
        assertError(() -> service.confirm(sameAdmin, 5L, approve), MemberErrorCode.REPORT_SAME_REVIEWER);
        assertThatThrownBy(() -> service.confirm(MANAGER, 5L, approve))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
        verify(sanctions, never()).apply(any(), anyBoolean());

        service.confirm(ADMIN, 5L, approve);
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.ACCEPTED);
        assertThat(report.getConfirmedMemo()).isEqualTo("증거 확인");
        assertThat(report.getConfirmedBy()).isEqualTo(8L);
        assertThat(report.getOpenKey()).isNull();
        verify(sanctions).apply(report, false);
    }

    @Test
    @DisplayName("1차 검토에서 신고 출처를 바로잡고, 2차에서 심각한 위반으로 확정하면 바로 제재한다")
    void sourceAndSerious() {
        UserReportEntity report = received(ReportReasonCode.THREAT);
        service.handle(MANAGER, 5L, new ReportDto.HandleRequest(true, "맞선에서 생긴 일", ReportReasonCode.THREAT, null, null,
                com.nova.anonymousplanet.member.constant.ReportSourceCode.MATCH));
        assertThat(report.getSource()).isEqualTo(com.nova.anonymousplanet.member.constant.ReportSourceCode.MATCH);

        service.confirm(ADMIN, 5L, new ReportDto.ConfirmRequest(true, "확인", true));
        verify(sanctions).apply(report, true);
    }

    @Test
    @DisplayName("2차에서 돌려보내면 이유가 남고 1차 검토를 다시 한다")
    void sendBack() {
        UserReportEntity report = received(ReportReasonCode.ABUSE);
        service.handle(MANAGER, 5L, accept(ReportReasonCode.ABUSE, null, null));
        service.confirm(ADMIN, 5L, new ReportDto.ConfirmRequest(false, "증거 부족", null));
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.RECEIVED);
        assertThat(report.getConfirmedMemo()).isEqualTo("증거 부족");
        assertThat(report.getOpenKey()).isNotNull();
        verify(sanctions, never()).apply(any(), anyBoolean());

        service.handle(MANAGER, 5L, accept(ReportReasonCode.SPAM, null, null));
        assertThat(report.getStatus()).isEqualTo(ReportStatusCode.REVIEWED);
        assertThat(report.getConfirmedMemo()).isNull();
    }

    @Test
    @DisplayName("없는 신고는 404")
    void notFound() {
        assertError(() -> service.getReport(9L), MemberErrorCode.REPORT_NOT_FOUND);
        assertError(() -> service.handle(MANAGER, 9L, accept(ReportReasonCode.SPAM, null, null)), MemberErrorCode.REPORT_NOT_FOUND);
    }
}
