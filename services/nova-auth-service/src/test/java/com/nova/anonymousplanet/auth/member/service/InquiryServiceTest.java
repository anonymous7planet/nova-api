package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.auth.member.entity.InquiryEntity;
import com.nova.anonymousplanet.auth.member.entity.InquiryFileEntity;
import com.nova.anonymousplanet.auth.member.repository.InquiryFileRepository;
import com.nova.anonymousplanet.auth.member.repository.InquiryRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : InquiryServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class InquiryServiceTest {

    /** 한국 시간으로 2026-12-26 00:30 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T15:30:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    private static final UserInfo MANAGER = new UserInfo(9L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");

    private final InquiryRepository inquiries = mock(InquiryRepository.class);
    private final InquiryFileRepository files = mock(InquiryFileRepository.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final InquiryService service = new InquiryService(inquiries, new InquiryFileService(files, storage), profiles, new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK), notifications, encryption, CLOCK);

    @BeforeEach
    void setUp() {
        TransactionSynchronizationManager.initSynchronization();
        when(encryption.encrypt(anyString())).thenAnswer(call -> "enc:" + call.getArgument(0));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
        when(inquiries.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 7L);
            return call.getArgument(0);
        });
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(mock(UserProfileEntity.class)));
        when(accounts.getLoginIds(java.util.List.of(9L))).thenReturn(java.util.Map.of(9L, "manager01"));
    }

    @AfterEach
    void clear() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private static InquiryDto.CreateRequest request(List<MultipartFile> files) {
        return new InquiryDto.CreateRequest(InquiryCategoryCode.ERROR, " 제목 ", "내용 & <b>", files);
    }

    private static MultipartFile text(String name) {
        return new MockMultipartFile("files", name, "text/html", "log".getBytes());
    }

    private static InquiryEntity inquiry(LocalDateTime inquiredAt) {
        InquiryEntity inquiry = InquiryEntity.create(1L, InquiryCategoryCode.ERROR, "enc:제목", "enc:내용", inquiredAt);
        ReflectionTestUtils.setField(inquiry, "id", 7L);
        return inquiry;
    }

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("문의: 승인 대기 회원도 할 수 있고, 제목과 내용을 암호화해 저장하며, 파일은 3개까지 붙인다")
    void create() {
        InquiryDto.Summary created = service.create(1L, request(List.of(text("a.txt"), text("b.txt"), text("c.txt"))));

        assertThat(created).isEqualTo(new InquiryDto.Summary(7L, InquiryCategoryCode.ERROR, "제목", InquiryStatusCode.RECEIVED, NOW, null));
        verify(encryption).encrypt("내용 & <b>");
        verify(files, org.mockito.Mockito.times(3)).save(any(InquiryFileEntity.class));
        assertThat(service.create(1L, request(null)).inquiryId()).as("파일이 없어도 된다").isEqualTo(7L);
    }

    @Test
    @DisplayName("문의: 파일 4개나 받을 수 없는 형식이면 400, 관리자 계정이면 403이고 아무것도 저장하지 않는다")
    void invalid() {
        assertCode(() -> service.create(1L, request(List.of(text("a.txt"), text("b.txt"), text("c.txt"), text("d.txt")))), AuthErrorCode.INQUIRY_FILE_COUNT);
        assertCode(() -> service.create(1L, request(List.of(text("a.html")))), AuthErrorCode.REPORT_FILE_INVALID);
        // 관리자 계정(2번)은 프로필이 없다
        assertCode(() -> service.create(2L, request(null)), CommonErrorCode.AUTH_FORBIDDEN);
        verify(inquiries, never()).save(any());
        verifyNoInteractions(storage);
    }

    @Test
    @DisplayName("문의: 하루 5개까지다. 하루는 한국 시간 0시부터 센다")
    void dailyLimit() {
        LocalDateTime koreanMidnight = LocalDateTime.of(2026, 12, 25, 15, 0); // UTC
        when(inquiries.countByUserIdAndInquiredAtGreaterThanEqual(1L, koreanMidnight)).thenReturn(4L, 5L);

        assertThat(service.create(1L, request(null))).as("5번째").isNotNull();
        assertCode(() -> service.create(1L, request(null)), AuthErrorCode.INQUIRY_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("문의 저장이 취소되면 이미 저장한 파일을 지운다")
    void deletesFilesOnRollback() {
        service.create(1L, request(List.of(text("a.txt"))));
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        verify(storage).delete(startsWith("inquiries/7/"));
    }

    @Test
    @DisplayName("다른 회원의 문의와 그 첨부 파일은 404")
    void othersInquiry() {
        when(inquiries.findByIdAndUserId(7L, 2L)).thenReturn(Optional.empty());
        assertCode(() -> service.getMyInquiry(2L, 7L), AuthErrorCode.INQUIRY_NOT_FOUND);
        assertCode(() -> service.loadMyFile(2L, 7L, 1L), AuthErrorCode.INQUIRY_NOT_FOUND);
        verifyNoInteractions(files, storage);
    }

    private void row(InquiryEntity inquiry, UserStatusCode status) {
        when(inquiries.findForAnswer(7L)).thenReturn(Optional.of(inquiry));
        when(inquiries.findRow(7L)).thenReturn(Optional.of(new InquiryRepository.Row(inquiry, "me", "별빛", status)));
    }

    @Test
    @DisplayName("답변: 암호화해 저장하고 회원에게 알리며, 다시 답하면 409")
    void answer() {
        row(inquiry(NOW.minusHours(30)), UserStatusCode.SUSPENDED);

        InquiryDto.AdminDetail detail = service.answer(MANAGER, 7L, " 답변 ");

        assertThat(detail.inquiry().answer()).isEqualTo("답변");
        assertThat(detail.inquiry().summary().status()).isEqualTo(InquiryStatusCode.ANSWERED);
        assertThat(detail.inquiry().summary().answeredAt()).isEqualTo(NOW);
        assertThat(detail.answeredBy()).isEqualTo("manager01");
        assertThat(detail.overdue()).as("답변하면 늦음 표시가 사라진다").isFalse();
        verify(notifications).notify(1L, NotificationTypeCode.INQUIRY_ANSWERED, null, null, 7L);
        assertCode(() -> service.answer(MANAGER, 7L, "다시"), AuthErrorCode.INQUIRY_ALREADY_ANSWERED);
        assertCode(() -> service.answer(MANAGER, 8L, "없음"), AuthErrorCode.INQUIRY_NOT_FOUND);
    }

    @Test
    @DisplayName("답변: 탈퇴한 회원에게는 알리지 않는다")
    void answerWithdrawn() {
        row(inquiry(NOW), UserStatusCode.WITHDRAWN);
        service.answer(MANAGER, 7L, "답변");
        verifyNoInteractions(notifications);
    }

    @Test
    @DisplayName("늦음 표시: 정확히 24시간부터다")
    void overdue() {
        row(inquiry(NOW.minusHours(24).plusSeconds(1)), UserStatusCode.NORMAL);
        assertThat(service.getInquiry(7L).overdue()).isFalse();
        row(inquiry(NOW.minusHours(24)), UserStatusCode.NORMAL);
        assertThat(service.getInquiry(7L).overdue()).isTrue();
    }
}
