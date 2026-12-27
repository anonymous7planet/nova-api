package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 회원가입(계정 만들기) 단위 테스트. 프로필 저장은 MemberProfileServiceTest */
@ExtendWith(MockitoExtension.class)
class MemberSignupServiceTest {

    @Mock private MemberAccountService memberAccountService;
    @Mock private SignupAgePolicy signupAgePolicy;
    @Mock private SignupEmailService signupEmailService;
    @Mock private SignupLimitService signupLimitService;
    @Mock private SignupApprovalService signupApprovalService;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private MemberSignupService memberSignupService;

    private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 1, 1);
    private static final MemberAccountDto.Created ACCOUNT = new MemberAccountDto.Created(7L, "user-uuid", UserStatusCode.NORMAL, null, null,
            "enc-city", "hash", "enc-district", GenderCode.FEMALE, BIRTH_DATE);

    private static MemberSignupDto.SignupRequest request() {
        return new MemberSignupDto.SignupRequest("user@example.com", "Password1!", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구",
                BIRTH_DATE, GenderCode.FEMALE, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.YES, null, "ticket");
    }

    @Test
    @DisplayName("계정을 만들고 계정 uuid와 이메일로 가입 이벤트를 한 번 알린다")
    void registersAndPublishes() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(UserEvent.Registered.class, registered -> {
            assertThat(registered.userUuid()).isEqualTo("user-uuid");
            assertThat(registered.email()).isEqualTo("user@example.com");
            assertThat(registered.registeredAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("가입할 수 없는 나이면 이메일 인증 확인도 계정 만들기도 하지 않는다")
    void rejectsAgeFirst() {
        org.mockito.Mockito.doThrow(new ForbiddenException(AuthErrorCode.SIGNUP_AGE_NOT_ALLOWED)).when(signupAgePolicy).check(BIRTH_DATE);
        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(memberAccountService, signupEmailService, eventPublisher);
    }

    @Test
    @DisplayName("승인제를 켰으면 계정을 만들 때 바로 승인 대기로 바꾸고, 꺼져 있으면 상태를 바꾸지 않는다")
    void waitsForApproval() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());
        verify(memberAccountService, never()).waitForApproval(any());

        when(signupApprovalService.isRequired()).thenReturn(true);
        memberSignupService.signup(request());
        verify(memberAccountService).waitForApproval(7L);
    }

    @Test
    @DisplayName("이메일 인증을 확인하고, 가입이 끝나면 확인증을 버린다")
    void checksEmailVerification() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        verify(signupEmailService).checkVerified("user@example.com", "ticket");
        verify(signupEmailService).complete("user@example.com");
    }

    @Test
    @DisplayName("가입 자리는 계정을 저장한 뒤 확인하고, 자리가 없으면 가입 이벤트를 알리지 않으며 이메일 확인증을 남긴다")
    void quotaFull() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);
        doThrow(new SignupQuotaFullException()).when(signupLimitService).checkAfterRegister(GenderCode.FEMALE);

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(SignupQuotaFullException.class);

        InOrder order = inOrder(memberAccountService, signupLimitService);
        order.verify(memberAccountService).register(any());
        order.verify(signupLimitService).checkAfterRegister(GenderCode.FEMALE);
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(signupEmailService, never()).complete(any());
    }

    @Test
    @DisplayName("이메일 인증을 하지 않았으면 계정을 만들지 않는다")
    void emailNotVerified() {
        doThrow(new EmailNotVerifiedException()).when(signupEmailService).checkVerified("user@example.com", "ticket");

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(EmailNotVerifiedException.class);

        verify(memberAccountService, never()).register(any());
    }

    @Test
    @DisplayName("계정 만들기에 필요한 값을 빠짐없이 자기 자리에 넘긴다")
    void passesAccountValues() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        verify(memberAccountService).register(new UserAuthCommand.RegisterCommand(
                "user@example.com", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구", BIRTH_DATE, GenderCode.FEMALE,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.YES));
    }

    @Test
    @DisplayName("이미 가입한 사람이면 가입 자리도 확인하지 않고 가입 이벤트도 알리지 않는다")
    void doesNothingWhenDuplicated() {
        when(memberAccountService.register(any())).thenThrow(new DuplicateEmailException());

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(DuplicateEmailException.class);

        verifyNoInteractions(signupLimitService, eventPublisher);
        verify(signupEmailService, never()).complete(any());
    }

    @Test
    @SuppressWarnings("deprecation")
    @DisplayName("가입 축하 메일 이벤트에는 템플릿이 쓰는 email만 담는다")
    void welcomeEmailHasOnlyEmail() {
        EmailSendEvent event = MemberSignupService.welcomeEmail("user@example.com");

        assertThat(event.email()).isEqualTo("user@example.com");
        assertThat(event.variables()).containsOnlyKeys("email");
    }
}
