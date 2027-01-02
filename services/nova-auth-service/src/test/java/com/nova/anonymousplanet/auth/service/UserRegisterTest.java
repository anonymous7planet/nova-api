package com.nova.anonymousplanet.auth.service;

import java.time.LocalDate;
import com.nova.anonymousplanet.core.constant.GenderCode;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.DuplicatePhoneNumberException;
import com.nova.anonymousplanet.auth.exception.user.RejoinRestrictedException;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.mockito.InOrder;
import java.time.LocalDateTime;
import java.util.Optional;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 공통 계정 만들기(UserAuthService.register) 단위 테스트 */
@ExtendWith(MockitoExtension.class)
class UserRegisterTest {

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private RejoinPolicy rejoinPolicy;
    @Mock private java.time.Clock clock;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserAuthService userAuthService;

    private static UserAuthCommand.RegisterCommand command() {
        return command("test-ci");
    }

    private static UserAuthCommand.RegisterCommand command(String ci) {
        return new UserAuthCommand.RegisterCommand(
                "user@example.com", "Password1!", "홍길동", "01012345678", ci, "서울", "강남구", LocalDate.of(1990, 5, 5), GenderCode.FEMALE,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
    }

    @Test
    @DisplayName("비밀번호와 개인정보는 각자 자기 값으로 암호화해 저장하고, 저장한 계정을 돌려준다")
    void savesEncrypted() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));
        when(passwordEncoder.encode("Password1!")).thenReturn("encoded");

        UserEntity user = userAuthService.register(command());

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        assertThat(user).isSameAs(saved.getValue());
        assertThat(user.getUuid()).isNotBlank();
        assertThat(user).extracting("emailHash", "phoneNumberHash", "ciHash", "password", "loginProvider", "isTermsAgreed", "isLocationAgreed", "birthDate", "gender")
                .containsExactly("hash:user@example.com", "hash:01012345678", "hash:test-ci", "encoded",
                        LoginProviderCode.LOCAL, YesNoCode.YES, YesNoCode.NO, LocalDate.of(1990, 5, 5), GenderCode.FEMALE);
        assertThat(user.getPrivacy())
                .extracting("email", "phoneNumber", "ci", "name", "city", "district")
                .containsExactly("enc:user@example.com", "enc:01012345678", "enc:test-ci", "enc:홍길동", "enc:서울", "enc:강남구");
    }

    @Test
    @DisplayName("이미 가입한 CI나 이메일이면 저장하지 않는다")
    void rejectsDuplicated() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        UserEntity active = existing(UserStatusCode.NORMAL);
        when(userRepository.findByCiHash("hash:test-ci")).thenReturn(Optional.of(active), Optional.empty());
        when(userRepository.findByEmailHash("hash:user@example.com")).thenReturn(Optional.empty(), Optional.of(active));

        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(DuplicateEmailException.class);
        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any());
    }

    private static UserEntity existing(UserStatusCode status) {
        UserEntity user = UserEntity.createUser("old-uuid", "hash:user@example.com", "hash:01012345678", "hash:test-ci", "encoded",
                LoginProviderCode.LOCAL, UserRoleCode.USER, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand("enc-email", "enc-phone", "enc-ci", "enc-name", "hash-name", "enc-city", "hash-city", "enc-district"));
        if (status == UserStatusCode.WITHDRAWN) {
            user.withdraw(LocalDateTime.of(2026, 1, 1, 0, 0));
        }
        return user;
    }

    @Test
    @DisplayName("이미 가입한 휴대폰 번호면 409(AUTH-409-02)이고 저장하지 않는다 (예전에는 DB 오류 500)")
    void rejectsDuplicatedPhone() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(userRepository.findByPhoneNumberHash("hash:01012345678")).thenReturn(Optional.of(existing(UserStatusCode.SUSPENDED)));

        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(DuplicatePhoneNumberException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("탈퇴한 계정과 겹치고 재가입이 막혀 있으면 403이고, 예전 계정은 그대로다")
    void rejoinRestricted() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        UserEntity withdrawn = existing(UserStatusCode.WITHDRAWN);
        when(userRepository.findByEmailHash("hash:user@example.com")).thenReturn(Optional.of(withdrawn));
        doThrow(new RejoinRestrictedException()).when(rejoinPolicy).checkCanRejoin(withdrawn);

        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(RejoinRestrictedException.class);

        assertThat(withdrawn.getEmailHash()).isEqualTo("hash:user@example.com");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("재가입이 허용되면 예전 계정의 이메일·휴대폰·CI를 풀어 주고 DB에 먼저 반영한 뒤 새 계정을 저장한다")
    void rejoinAllowed() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));
        UserEntity withdrawn = existing(UserStatusCode.WITHDRAWN);
        when(userRepository.findByCiHash("hash:test-ci")).thenReturn(Optional.of(withdrawn));
        when(userRepository.findByEmailHash("hash:user@example.com")).thenReturn(Optional.of(withdrawn));
        when(userRepository.findByPhoneNumberHash("hash:01012345678")).thenReturn(Optional.of(withdrawn));

        UserEntity user = userAuthService.register(command());

        assertThat(user.getEmailHash()).isEqualTo("hash:user@example.com");
        assertThat(withdrawn).extracting("emailHash", "phoneNumberHash", "ciHash").containsExactly("released:old-uuid", "released:old-uuid", null);
        assertThat(withdrawn.getPrivacy()).extracting("email", "phoneNumber", "ci").containsExactly("released:old-uuid", "released:old-uuid", null);
        assertThat(withdrawn.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
        InOrder order = inOrder(rejoinPolicy, userRepository);
        order.verify(rejoinPolicy).checkCanRejoin(withdrawn);
        order.verify(userRepository).flush();
        order.verify(userRepository).save(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    @DisplayName("CI가 없으면 CI 중복 검사를 건너뛰고 비워서 저장한다 (이메일 중복 검사는 그대로)")
    void registersWithoutCi(String ci) {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> i.getArgument(0) == null ? null : "hash:" + i.getArgument(0));
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> i.getArgument(0) == null ? null : "enc:" + i.getArgument(0));

        UserEntity user = userAuthService.register(command(ci));

        assertThat(user.getCiHash()).isNull();
        assertThat(user.getPrivacy().getCi()).isNull();
        verify(userRepository, never()).findByCiHash(any());
        verify(userRepository).findByEmailHash("hash:user@example.com");
    }

    @Test
    @DisplayName("계정 만들기 값을 문자로 찍어도 비밀번호와 개인정보가 나오지 않는다")
    void commandHidesSecrets() {
        assertThat(command().toString()).doesNotContain("Password1!", "user@example.com", "홍길동", "01012345678", "test-ci", "강남구");
    }
}
