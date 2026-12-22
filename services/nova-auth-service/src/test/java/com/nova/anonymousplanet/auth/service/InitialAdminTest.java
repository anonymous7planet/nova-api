package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.InitialAdminProperties;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InitialAdminTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 첫 관리자 만들기 테스트 (서버 시작 때 한 번, 관리자가 없을 때만)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ExtendWith(MockitoExtension.class)
class InitialAdminTest {

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private RejoinPolicy rejoinPolicy;
    @Mock private java.time.Clock clock;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private ObjectProvider<LoginProfileProvider> loginProfileProvider;

    @InjectMocks
    private UserAuthService service;

    @Test
    @DisplayName("관리자가 없으면 ADMIN 계정을 만든다: 비밀번호 인코딩, 개인정보 암호화, 휴대폰 칸은 계정마다 다른 값")
    void creates() {
        when(encryptionProvider.hashForSearch("admin@nova.test")).thenReturn("hash-admin");
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));
        when(passwordEncoder.encode("Admin1234!")).thenReturn("encoded");

        assertThat(service.createInitialAdminIfAbsent("admin@nova.test", "Admin1234!")).isTrue();

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        UserEntity admin = saved.getValue();
        assertThat(admin.getRole()).isEqualTo(UserRoleCode.ADMIN);
        assertThat(admin.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(admin.getLoginProvider()).isEqualTo(LoginProviderCode.LOCAL);
        assertThat(admin.getPassword()).isEqualTo("encoded");
        assertThat(admin.getEmailHash()).isEqualTo("hash-admin");
        assertThat(admin.getPhoneNumberHash()).isEqualTo("admin:" + admin.getUuid());
        assertThat(admin.getCiHash()).isNull();
        assertThat(admin.getPrivacy().getEmail()).isEqualTo("enc:admin@nova.test");
        assertThat(admin.getPrivacy().getName()).isEqualTo("enc:관리자");
    }

    @Test
    @DisplayName("ADMIN 이 이미 있으면 만들지 않는다 (다시 시작해도 한 번만)")
    void skipsWhenAdminExists() {
        when(userRepository.existsByRole(UserRoleCode.ADMIN)).thenReturn(true);

        assertThat(service.createInitialAdminIfAbsent("admin@nova.test", "Admin1234!")).isFalse();
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("같은 이메일 계정이 있으면 만들지 않는다")
    void skipsWhenEmailUsed() {
        when(encryptionProvider.hashForSearch("admin@nova.test")).thenReturn("hash-admin");
        when(userRepository.existsByEmailHash("hash-admin")).thenReturn(true);

        assertThat(service.createInitialAdminIfAbsent("admin@nova.test", "Admin1234!")).isFalse();
        verify(userRepository, never()).save(any());
    }

    @ParameterizedTest(name = "{0} / {1}")
    @CsvSource({"not-an-email, Admin1234!", "admin@nova.test, short", "admin@nova.test, password1234"})
    @DisplayName("이메일 형식이 아니거나 비밀번호가 가입 규칙에 맞지 않으면 서버 시작을 멈춘다 (예외 메시지에 비밀번호가 없다)")
    void rejectsInvalid(String email, String password) {
        assertThatThrownBy(() -> service.createInitialAdminIfAbsent(email, password))
                .isInstanceOf(IllegalStateException.class)
                .message().doesNotContain(password);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("시작 실행기: 설정이 없으면 건너뛰고, 있으면 이메일 앞뒤 공백을 지워 넘긴다")
    void initializer() throws Exception {
        UserAuthService userAuthService = mock(UserAuthService.class);

        new InitialAdminInitializer(new InitialAdminProperties(null, "Admin1234!"), userAuthService).run(null);
        new InitialAdminInitializer(new InitialAdminProperties(" ", " "), userAuthService).run(null);
        verify(userAuthService, never()).createInitialAdminIfAbsent(any(), any());

        new InitialAdminInitializer(new InitialAdminProperties(" admin@nova.test ", "Admin1234!"), userAuthService).run(null);
        verify(userAuthService).createInitialAdminIfAbsent("admin@nova.test", "Admin1234!");
    }

    @Test
    @DisplayName("설정 값을 문자열로 찍어도 비밀번호는 가린다")
    void propertiesHidePassword() {
        assertThat(new InitialAdminProperties("admin@nova.test", "Admin1234!").toString())
                .contains("admin@nova.test").doesNotContain("Admin1234!");
    }
}
