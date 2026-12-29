package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.inquiry.GuestInquiryLookupLimitException;
import com.nova.anonymousplanet.auth.exception.inquiry.InquiryLimitException;
import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.GuestInquiryDto;
import com.nova.anonymousplanet.auth.member.entity.GuestInquiryEntity;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : GuestInquiryServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 문의 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class GuestInquiryServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    private static final String NO = "7KQ2-M9XD-R4TA";
    private static final UserInfo MANAGER = new UserInfo(9L, "manager", UserRoleCode.MANAGER, UserStatusCode.NORMAL, "10.0.0.1");

    private final GuestInquiryRepository inquiries = mock(GuestInquiryRepository.class);
    private final GuestInquiryLimiter limiter = mock(GuestInquiryLimiter.class);
    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final PasswordEncoder passwords = new BCryptPasswordEncoder(4);
    private final GuestInquiryService service = new GuestInquiryService(inquiries, limiter, new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK), encryption, passwords, CLOCK);

    @BeforeEach
    void setUp() {
        when(encryption.encrypt(anyString())).thenAnswer(call -> "enc:" + call.getArgument(0));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
        when(inquiries.save(any())).thenAnswer(call -> call.getArgument(0));
        when(accounts.getLoginIds(java.util.List.of(9L))).thenReturn(java.util.Map.of(9L, "manager01"));
    }

    private static GuestInquiryDto.CreateRequest request() {
        return new GuestInquiryDto.CreateRequest(GuestInquiryCategoryCode.PARTNERSHIP, " 김노바 ", " guest@example.com ", " 제목 ", "내용 & <b>", " pass12 ", YesNoCode.YES);
    }

    private GuestInquiryEntity saved(LocalDateTime inquiredAt) {
        GuestInquiryEntity inquiry = GuestInquiryEntity.builder().inquiryNo(NO).category(GuestInquiryCategoryCode.SERVICE).name("enc:김노바")
                .email("enc:guest@example.com").title("enc:제목").content("enc:내용").password(passwords.encode("pass12")).inquiredAt(inquiredAt).build();
        ReflectionTestUtils.setField(inquiry, "id", 7L);
        when(inquiries.findByInquiryNo(NO)).thenReturn(Optional.of(inquiry));
        when(inquiries.findById(7L)).thenReturn(Optional.of(inquiry));
        when(inquiries.findForAnswer(7L)).thenReturn(Optional.of(inquiry));
        return inquiry;
    }

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("문의: 개인정보와 내용은 암호화, 비밀번호는 입력한 그대로 해시로 저장하고 접수 번호를 준다")
    void create() {
        GuestInquiryDto.CreateResponse response = service.create("1.2.3.4", request());

        ArgumentCaptor<GuestInquiryEntity> captor = ArgumentCaptor.forClass(GuestInquiryEntity.class);
        verify(inquiries).save(captor.capture());
        GuestInquiryEntity inquiry = captor.getValue();
        assertThat(response).isEqualTo(new GuestInquiryDto.CreateResponse(inquiry.getInquiryNo(), NOW));
        assertThat(response.inquiryNo()).matches("([2-9A-HJ-NP-Z]{4}-){2}[2-9A-HJ-NP-Z]{4}");
        assertThat(inquiry).extracting("name", "email", "title", "content", "privacyAgreedAt")
                .containsExactly("enc:김노바", "enc:guest@example.com", "enc:제목", "enc:내용 & <b>", NOW);
        assertThat(inquiry.getPassword()).doesNotContain("pass12");
        assertThat(passwords.matches(" pass12 ", inquiry.getPassword())).isTrue();
        verify(limiter).checkDaily("1.2.3.4");
    }

    @Test
    @DisplayName("문의: 하루 제한을 넘으면 저장하지 않고, 접수 번호는 매번 다르다")
    void createLimit() {
        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            numbers.add(service.create("1.2.3.4", request()).inquiryNo());
        }
        assertThat(numbers).hasSize(50);

        doThrow(new InquiryLimitException()).when(limiter).checkDaily("9.9.9.9");
        assertCode(() -> service.create("9.9.9.9", request()), AuthErrorCode.INQUIRY_LIMIT_EXCEEDED);
        verify(inquiries, org.mockito.Mockito.times(50)).save(any());
    }

    @Test
    @DisplayName("요청을 글자로 바꿔도(로그) 개인정보와 비밀번호가 나오지 않는다")
    void hidesPersonalInfo() {
        assertThat(request().toString()).doesNotContain("김노바", "guest@", "제목", "pass12");
        assertThat(new GuestInquiryDto.LookupRequest(NO, "pass12").toString()).doesNotContain(NO, "pass12");
    }

    @ParameterizedTest
    @ValueSource(strings = {NO, "7kq2m9xdr4ta", " 7KQ2 M9XD R4TA "})
    @DisplayName("답변 확인: 소문자이거나 -가 없어도 찾고, 맞으면 틀린 횟수를 지운다")
    void lookup(String inquiryNo) {
        saved(NOW);
        assertThat(service.lookup(new GuestInquiryDto.LookupRequest(inquiryNo, "pass12"))).isEqualTo(new GuestInquiryDto.LookupResponse(
                GuestInquiryCategoryCode.SERVICE, "제목", "내용", InquiryStatusCode.RECEIVED, NOW, null, null));
        verify(limiter).checkLookup(NO);
        verify(limiter).resetLookup(NO);
    }

    @Test
    @DisplayName("답변 확인: 번호가 없거나 비밀번호가 틀리면 똑같이 404이고, 여러 번 틀려 막히면 맞는 비밀번호도 429")
    void lookupMismatch() {
        saved(NOW);
        assertCode(() -> service.lookup(new GuestInquiryDto.LookupRequest(NO, "wrong1")), AuthErrorCode.GUEST_INQUIRY_MISMATCH);
        assertCode(() -> service.lookup(new GuestInquiryDto.LookupRequest("2222-2222-2222", "pass12")), AuthErrorCode.GUEST_INQUIRY_MISMATCH);
        assertCode(() -> service.lookup(new GuestInquiryDto.LookupRequest("-", "pass12")), AuthErrorCode.GUEST_INQUIRY_MISMATCH);
        verify(limiter, never()).resetLookup(any());

        doThrow(new GuestInquiryLookupLimitException()).when(limiter).checkLookup(NO);
        assertCode(() -> service.lookup(new GuestInquiryDto.LookupRequest(NO, "pass12")), AuthErrorCode.GUEST_INQUIRY_LOOKUP_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("답변: 암호화해 저장하고 문의한 사람에게 보이며, 다시 답하면 409, 없는 번호면 404")
    void answer() {
        saved(NOW.minusHours(30));
        GuestInquiryDto.AdminDetail detail = service.answer(MANAGER, 7L, " 답변 ");
        assertThat(detail.answer()).isEqualTo("답변");
        assertThat(detail.answeredBy()).isEqualTo("manager01");
        assertThat(detail.email()).isEqualTo("guest@example.com");
        assertThat(detail.overdue()).isFalse();
        assertThat(service.lookup(new GuestInquiryDto.LookupRequest(NO, "pass12")).answer()).isEqualTo("답변");
        assertCode(() -> service.answer(MANAGER, 7L, "다시"), AuthErrorCode.INQUIRY_ALREADY_ANSWERED);
        assertCode(() -> service.answer(MANAGER, 8L, "없음"), AuthErrorCode.INQUIRY_NOT_FOUND);
        assertCode(() -> service.getInquiry(8L), AuthErrorCode.INQUIRY_NOT_FOUND);
    }

    @Test
    @DisplayName("늦음 표시: 정확히 24시간부터다")
    void overdue() {
        saved(NOW.minusHours(24).plusSeconds(1));
        assertThat(service.getInquiry(7L).overdue()).isFalse();
        saved(NOW.minusHours(24));
        assertThat(service.getInquiry(7L).overdue()).isTrue();
    }
}
