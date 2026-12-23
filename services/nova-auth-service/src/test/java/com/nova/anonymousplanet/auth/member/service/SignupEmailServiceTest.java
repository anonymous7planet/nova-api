package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.member.configuration.MemberSignupProperties;
import com.nova.anonymousplanet.auth.service.EmailVerificationService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.nova.anonymousplanet.auth.constant.VerificationPurposeCode.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 가입 이메일 인증: 메일 발송 대상과 확인증 검사 (설정을 켰을 때·껐을 때) */
class SignupEmailServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String HASH = "email-hash";

    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final SignupLimitService limits = mock(SignupLimitService.class);
    private final EmailVerificationService verification = mock(EmailVerificationService.class);
    private final EmailEventProducer producer = mock(EmailEventProducer.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);

    @BeforeEach
    void setUp() {
        when(encryption.hashForSearch(EMAIL)).thenReturn(HASH);
    }

    private SignupEmailService service(boolean required) {
        return new SignupEmailService(userAuthService, limits, verification, producer, encryption, new MemberSignupProperties(required));
    }

    @Test
    @DisplayName("가입할 수 있는 이메일이면 인증번호 메일을 보낸다")
    void sendsCode() {
        when(verification.issue(SIGNUP, HASH)).thenReturn("123456");

        service(true).requestCode(EMAIL);

        verify(producer).send(EMAIL, MemberEmail.VERIFY_CODE, Map.of("code", "123456"));
    }

    @Test
    @DisplayName("이미 가입한 이메일이면 409 이고, 번호를 만들지도 메일을 보내지도 않는다")
    void duplicateEmail() {
        doThrow(new DuplicateEmailException()).when(userAuthService).checkEmailAvailable(EMAIL);

        assertThatThrownBy(() -> service(true).requestCode(EMAIL)).isInstanceOf(DuplicateEmailException.class);

        verifyNoInteractions(verification, producer);
    }

    @Test
    @DisplayName("가입 자리가 없으면 메일을 보내지 않는다")
    void closed() {
        doThrow(new SignupQuotaFullException()).when(limits).checkOpen();

        assertThatThrownBy(() -> service(true).requestCode(EMAIL)).isInstanceOf(SignupQuotaFullException.class);

        verifyNoInteractions(verification, producer);
    }

    @Test
    @DisplayName("번호를 확인하면 확인증을 돌려준다")
    void verifyReturnsTicket() {
        when(verification.confirm(SIGNUP, HASH, "123456")).thenReturn("ticket");

        assertThat(service(true).verify(EMAIL, "123456")).isEqualTo("ticket");
    }

    @Test
    @DisplayName("켰을 때: 확인증이 맞으면 통과하고, 없거나 틀리면 AUTH-400-10")
    void required() {
        when(verification.isValidTicket(SIGNUP, HASH, "ticket")).thenReturn(true);

        assertThatCode(() -> service(true).checkVerified(EMAIL, "ticket")).doesNotThrowAnyException();
        assertThatThrownBy(() -> service(true).checkVerified(EMAIL, "wrong")).isInstanceOf(EmailNotVerifiedException.class);
        assertThatThrownBy(() -> service(true).checkVerified(EMAIL, null)).isInstanceOf(EmailNotVerifiedException.class);

        service(true).complete(EMAIL);
        verify(verification).removeTicket(SIGNUP, HASH);
    }

    @Test
    @DisplayName("껐을 때: 확인증이 없어도 통과한다 (프론트가 붙이기 전)")
    void notRequired() {
        assertThatCode(() -> service(false).checkVerified(EMAIL, null)).doesNotThrowAnyException();
        service(false).complete(EMAIL);

        verifyNoInteractions(verification);
    }
}
