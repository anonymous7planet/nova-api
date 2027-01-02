package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.PasswordResetDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.verification.ExpiredVerificationCodeException;
import com.nova.anonymousplanet.auth.exception.verification.InvalidVerificationCodeException;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import static com.nova.anonymousplanet.auth.constant.VerificationPurposeCode.PASSWORD_RESET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 비밀번호 찾기: 메일을 보내는 대상, 새 비밀번호 저장과 뒤처리 */
@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String HASH = "email-hash";
    private static final String CODE = "123456";
    private static final String NEW_PASSWORD = "NewPassword1!";

    @Mock private UserRepository userRepository;
    @Mock private EmailVerificationService emailVerificationService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private TokenService tokenService;
    @Mock private EmailEventProducer emailEventProducer;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;

    @InjectMocks
    private PasswordResetService service;

    @BeforeEach
    void setUp() {
        when(encryptionProvider.hashForSearch(EMAIL)).thenReturn(HASH);
        lenient().when(encryptionProvider.decrypt("enc-email")).thenReturn(EMAIL);
        lenient().when(emailVerificationService.issue(PASSWORD_RESET, HASH)).thenReturn(CODE);
        lenient().when(emailVerificationService.expireMinutes()).thenReturn(5L);
    }

    private UserEntity saved(String password, UserRoleCode role) {
        UserEntity user = UserEntity.createUser("uuid-7", HASH, "phone-hash", null, password, LoginProviderCode.LOCAL, role,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand("enc-email", "enc-phone", null, "enc-name", "hash-name", "enc-city", "hash-city", "enc-district"));
        when(userRepository.findByEmailHash(HASH)).thenReturn(Optional.of(user));
        return user;
    }

    private void requestCode() {
        service.requestCode(new PasswordResetDto.CodeRequest(EMAIL));
    }

    private void reset() {
        service.reset(new PasswordResetDto.ResetRequest(EMAIL, CODE, NEW_PASSWORD, NEW_PASSWORD));
    }

    @Test
    @DisplayName("일반 회원에게 인증번호 메일을 보낸다")
    void sendsCode() {
        saved("encoded-old", UserRoleCode.USER);

        requestCode();

        verify(emailEventProducer).send(EMAIL, AuthEmail.PASSWORD_RESET_CODE, Map.of("code", CODE, "expireMinutes", 5L));
    }

    @Test
    @DisplayName("없는 이메일도 번호 발급(횟수 세기)까지 똑같이 하고, 오류 없이 메일만 보내지 않는다")
    void unknownEmail() {
        when(userRepository.findByEmailHash(HASH)).thenReturn(Optional.empty());

        requestCode();

        verify(emailVerificationService).issue(PASSWORD_RESET, HASH);
        verifyNoInteractions(emailEventProducer);
    }

    @Test
    @DisplayName("관리자에게는 메일을 보내지 않는다")
    void adminIsExcluded() {
        saved("encoded-old", UserRoleCode.ADMIN);
        requestCode();
        verifyNoInteractions(emailEventProducer);
    }

    @Test
    @DisplayName("비밀번호가 없는 계정(소셜 가입)에는 메일을 보내지 않는다")
    void socialIsExcluded() {
        saved(null, UserRoleCode.USER);
        requestCode();
        verifyNoInteractions(emailEventProducer);
    }

    @Test
    @DisplayName("탈퇴한 계정에는 메일을 보내지 않는다")
    void withdrawnIsExcluded() {
        saved("encoded-old", UserRoleCode.USER).withdraw(LocalDateTime.of(2026, 12, 1, 0, 0));
        requestCode();
        verifyNoInteractions(emailEventProducer);
    }

    @Test
    @DisplayName("새 비밀번호를 저장하고, 번호를 버리고, 잠금을 풀고, 모든 기기를 로그아웃한다")
    void resets() {
        UserEntity user = saved("encoded-old", UserRoleCode.USER);
        when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("encoded-new");

        reset();

        assertThat(user.getPassword()).isEqualTo("encoded-new");
        verify(emailVerificationService).verify(PASSWORD_RESET, HASH, CODE);
        verify(emailVerificationService).consume(PASSWORD_RESET, HASH);
        verify(loginAttemptService).unlock(HASH);
        verify(tokenService).logoutAll("uuid-7");
    }

    @Test
    @DisplayName("번호가 틀리면 계정을 찾지도 않고 아무것도 바꾸지 않는다")
    void wrongCode() {
        doThrow(new InvalidVerificationCodeException()).when(emailVerificationService).verify(PASSWORD_RESET, HASH, CODE);

        assertThatThrownBy(this::reset).isInstanceOf(InvalidVerificationCodeException.class);

        verifyNoInteractions(userRepository, tokenService, loginAttemptService);
    }

    @Test
    @DisplayName("예전 비밀번호와 같으면 AUTH-400-07 이고, 번호는 버리지 않아 다시 보낼 수 있다")
    void sameAsOld() {
        UserEntity user = saved("encoded-old", UserRoleCode.USER);
        when(passwordEncoder.matches(NEW_PASSWORD, "encoded-old")).thenReturn(true);

        assertThatThrownBy(this::reset).isInstanceOf(SameAsOldPasswordException.class);

        assertThat(user.getPassword()).isEqualTo("encoded-old");
        verify(emailVerificationService, never()).consume(any(), any());
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("관리자 이메일의 번호를 우연히 맞혀도 바꿀 수 없다")
    void adminCannotReset() {
        UserEntity admin = saved("encoded-old", UserRoleCode.ADMIN);

        assertThatThrownBy(this::reset).isInstanceOf(ExpiredVerificationCodeException.class);

        assertThat(admin.getPassword()).isEqualTo("encoded-old");
    }
}
