package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.constant.LoginProviderCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 공통 계정 만들기(UserAuthService.register) 단위 테스트 */
@ExtendWith(MockitoExtension.class)
class UserRegisterTest {

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private ObjectProvider<LoginProfileProvider> loginProfileProvider;

    @InjectMocks
    private UserAuthService userAuthService;

    private static UserAuthCommand.RegisterCommand command() {
        return new UserAuthCommand.RegisterCommand(
                "user@example.com", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구",
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO, LoginProviderCode.KAKAO);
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
        assertThat(user).extracting("emailHash", "phoneNumberHash", "ciHash", "password", "loginProvider", "isTermsAgreed", "isLocationAgreed")
                .containsExactly("hash:user@example.com", "hash:01012345678", "hash:test-ci", "encoded",
                        LoginProviderCode.KAKAO, YesNoCode.YES, YesNoCode.NO);
        assertThat(user.getPrivacy())
                .extracting("email", "phoneNumber", "ci", "name", "city", "district")
                .containsExactly("enc:user@example.com", "enc:01012345678", "enc:test-ci", "enc:홍길동", "enc:서울", "enc:강남구");
    }

    @Test
    @DisplayName("이미 가입한 CI나 이메일이면 저장하지 않는다")
    void rejectsDuplicated() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(userRepository.existsByCiHash("hash:test-ci")).thenReturn(true, false);
        when(userRepository.existsByEmailHash("hash:user@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(DuplicateEmailException.class);
        assertThatThrownBy(() -> userAuthService.register(command())).isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("계정 만들기 값을 문자로 찍어도 비밀번호와 개인정보가 나오지 않는다")
    void commandHidesSecrets() {
        assertThat(command().toString()).doesNotContain("Password1!", "user@example.com", "홍길동", "01012345678", "test-ci", "강남구");
    }
}
