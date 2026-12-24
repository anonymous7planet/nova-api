package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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
    private static final UserInfo MANAGER = new UserInfo(9L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");

    private final UserReportRepository reports = mock(UserReportRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserReportFileService files = mock(UserReportFileService.class);
    private final UserReportService service = new UserReportService(reports, users, files, CLOCK);

    @BeforeEach
    void setUp() {
        when(reports.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        user(1L, "me", UserRoleCode.USER, UserStatusCode.NORMAL);
        user(2L, "target", UserRoleCode.USER, UserStatusCode.NORMAL);
    }

    private void user(Long id, String uuid, UserRoleCode role, UserStatusCode status) {
        UserEntity user = UserEntity.builder().id(id).uuid(uuid).role(role).status(status).build();
        when(users.findById(id)).thenReturn(Optional.of(user));
        when(users.findByUuid(uuid)).thenReturn(Optional.of(user));
    }

    private static ReportDto.CreateRequest request(String target, ReportReasonCode reason, String description) {
        return new ReportDto.CreateRequest(target, reason, description);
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
        verify(reports).increaseReportCount(2L);
    }

    @Test
    @DisplayName("본인 신고와, 기타 사유인데 내용이 없는 신고는 400")
    void invalidReport() {
        assertError(() -> service.report(1L, request("me", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.SELF_REPORT);
        assertError(() -> service.report(1L, request("target", ReportReasonCode.OTHER, " "), List.of()), AuthErrorCode.REPORT_DESCRIPTION_REQUIRED);
        verify(reports, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @CsvSource({"USER, WITHDRAWN", "ADMIN, NORMAL", "ANALYST, NORMAL"})
    @DisplayName("탈퇴한 회원과 관리자 계정, 없는 회원은 404")
    void targetNotFound(UserRoleCode role, UserStatusCode status) {
        user(3L, "other", role, status);
        assertError(() -> service.report(1L, request("other", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.USER_NOT_FOUND);
        assertError(() -> service.report(1L, request("none", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.USER_NOT_FOUND);
    }

    @Test
    @DisplayName("첨부 파일이 잘못되면 신고도 저장하지 않는다")
    void invalidFile() {
        when(files.check(any())).thenThrow(new com.nova.anonymousplanet.core.exception.category.BadRequestException(AuthErrorCode.REPORT_FILE_COUNT));
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.REPORT_FILE_COUNT);
        verify(reports, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("관리자 계정은 신고할 수 없다")
    void adminCannotReport() {
        user(4L, "admin", UserRoleCode.ADMIN, UserStatusCode.NORMAL);
        assertThatThrownBy(() -> service.report(4L, request("target", ReportReasonCode.SPAM, null), List.of()))
                .isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
    }

    @Test
    @DisplayName("처리 전 신고가 있거나 동시에 먼저 저장되면 409 이고 횟수를 늘리지 않는다")
    void duplicate() {
        when(reports.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.REPORT_ALREADY_RECEIVED);
        when(reports.existsByOpenKey("1:2")).thenReturn(true);
        assertError(() -> service.report(1L, request("target", ReportReasonCode.SPAM, null), List.of()), AuthErrorCode.REPORT_ALREADY_RECEIVED);
        verify(reports, never()).increaseReportCount(any());
    }

    @ParameterizedTest
    @CsvSource({"true, ACCEPTED", "false, REJECTED"})
    @DisplayName("매니저가 처리하면 결과·메모·처리한 사람이 남고, 다시 처리하면 409")
    void handle(boolean accepted, ReportStatusCode expected) {
        UserReportEntity report = UserReportEntity.create(1L, 2L, ReportReasonCode.ABUSE, null);
        when(reports.findForHandling(5L)).thenReturn(Optional.of(report));
        when(reports.findRow(5L)).thenReturn(Optional.of(new UserReportRepository.Row(5L, expected, ReportReasonCode.ABUSE, null, null, null, "확인함", "manager01",
                "target", "상대", UserStatusCode.NORMAL, 1, "me", "나", UserStatusCode.NORMAL, 0)));
        ReportDto.HandleRequest request = new ReportDto.HandleRequest(accepted, " 확인함 ");

        assertThat(service.handle(MANAGER, 5L, request).handledByLoginId()).isEqualTo("manager01");
        assertThat(report.getStatus()).isEqualTo(expected);
        assertThat(report.getHandledMemo()).isEqualTo("확인함");
        assertThat(report.getHandledBy()).isEqualTo(9L);
        assertThat(report.getHandledAt()).isEqualTo(LocalDateTime.of(2026, 12, 24, 10, 0));
        assertThat(report.getOpenKey()).as("다시 신고할 수 있다").isNull();
        assertError(() -> service.handle(MANAGER, 5L, request), AuthErrorCode.REPORT_ALREADY_HANDLED);
    }

    @Test
    @DisplayName("없는 신고는 404")
    void notFound() {
        assertError(() -> service.getReport(9L), AuthErrorCode.REPORT_NOT_FOUND);
        assertError(() -> service.handle(MANAGER, 9L, new ReportDto.HandleRequest(true, "메모")), AuthErrorCode.REPORT_NOT_FOUND);
    }
}
