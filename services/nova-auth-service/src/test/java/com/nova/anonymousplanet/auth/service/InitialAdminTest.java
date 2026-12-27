package com.nova.anonymousplanet.auth.service;

import org.springframework.context.ApplicationEventPublisher;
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

import java.util.List;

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
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserAuthService service;

    @Test
    @DisplayName("관리자가 없으면 ADMIN 계정을 만든다: 아이디는 소문자, 비밀번호 인코딩, 이메일·휴대폰 칸은 계정마다 다른 값")
    void creates() {
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));
        when(passwordEncoder.encode("Admin1234!")).thenReturn("encoded");

        service.prepareInitialAdmin("Planet01", "Admin1234!");

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        UserEntity admin = saved.getValue();
        assertThat(admin.getRole()).isEqualTo(UserRoleCode.SYSTEM);
        assertThat(admin.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(admin.getLoginProvider()).isEqualTo(LoginProviderCode.LOCAL);
        assertThat(admin.getLoginId()).isEqualTo("planet01");
        assertThat(admin.getPassword()).isEqualTo("encoded");
        assertThat(admin.isPasswordChangeNeeded()).as("직접 정한 비밀번호라 바꾸지 않아도 된다").isFalse();
        assertThat(admin.getEmailHash()).isEqualTo("admin:" + admin.getUuid());
        assertThat(admin.getPhoneNumberHash()).isEqualTo("admin:" + admin.getUuid());
        assertThat(admin.getCiHash()).isNull();
        assertThat(admin.getPrivacy().getName()).isEqualTo("enc:관리자");
    }

    private static UserEntity admin(String loginId) {
        return UserEntity.createAdminUser("uuid-" + loginId, loginId, "encoded-old", UserRoleCode.SYSTEM);
    }

    private void existing(UserEntity... admins) {
        when(userRepository.existsByRole(UserRoleCode.SYSTEM)).thenReturn(true);
        when(userRepository.findAllByRoleAndStatusNot(UserRoleCode.SYSTEM, UserStatusCode.WITHDRAWN)).thenReturn(List.of(admins));
    }

    @Test
    @DisplayName("아이디 없는 관리자가 한 명뿐이면 아이디를 붙이고 비밀번호는 그대로 둔다 (비밀번호 설정이 없어도 된다)")
    void assignsToOnlyAdmin() {
        UserEntity legacy = admin(null);
        existing(legacy);

        service.prepareInitialAdmin("Planet01", null);

        assertThat(legacy.getLoginId()).isEqualTo("planet01");
        assertThat(legacy.getPassword()).isEqualTo("encoded-old");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("아이디를 가진 관리자가 이미 있으면 아무것도 바꾸지 않는다 (다시 시작해도 한 번만)")
    void skipsWhenAdminHasLoginId() {
        UserEntity current = admin("master01");
        UserEntity legacy = admin(null);
        existing(current, legacy);

        service.prepareInitialAdmin("planet01", "Admin1234!");

        assertThat(current.getLoginId()).isEqualTo("master01");
        assertThat(legacy.getLoginId()).isNull();
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("아이디 없는 관리자가 여러 명이면 누구에게도 붙이지 않는다")
    void skipsWhenManyLegacyAdmins() {
        UserEntity first = admin(null);
        UserEntity second = admin(null);
        existing(first, second);

        service.prepareInitialAdmin("planet01", "Admin1234!");

        assertThat(first.getLoginId()).isNull();
        assertThat(second.getLoginId()).isNull();
    }

    @Test
    @DisplayName("같은 아이디를 다른 계정이 쓰고 있으면 만들지도 붙이지도 않는다")
    void skipsWhenLoginIdUsed() {
        when(userRepository.existsByLoginId("planet01")).thenReturn(true);
        service.prepareInitialAdmin("planet01", "Admin1234!");
        verify(userRepository, never()).save(any());

        UserEntity legacy = admin(null);
        existing(legacy);
        service.prepareInitialAdmin("planet01", "Admin1234!");
        assertThat(legacy.getLoginId()).isNull();
    }

    @Test
    @DisplayName("관리자가 없는데 비밀번호 설정이 없으면 만들지 않는다")
    void skipsWithoutPassword() {
        service.prepareInitialAdmin("planet01", " ");
        verify(userRepository, never()).save(any());
    }

    @ParameterizedTest(name = "{0} / {1}")
    @CsvSource({"admin@nova.test, Admin1234!", "abc, Admin1234!", "1planet, Admin1234!", "planet01, short", "planet01, password1234"})
    @DisplayName("아이디 형식이나 비밀번호 규칙이 틀리면 서버 시작을 멈춘다 (예외 메시지에 비밀번호가 없다)")
    void rejectsInvalid(String loginId, String password) {
        assertThatThrownBy(() -> service.prepareInitialAdmin(loginId, password))
                .isInstanceOf(IllegalStateException.class)
                .message().doesNotContain(password);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("시작 실행기: 아이디가 없으면 건너뛰고, 있으면 앞뒤 공백을 지워 넘긴다")
    void initializer() throws Exception {
        UserAuthService userAuthService = mock(UserAuthService.class);

        new InitialAdminInitializer(new InitialAdminProperties(null, "Admin1234!"), userAuthService).run(null);
        new InitialAdminInitializer(new InitialAdminProperties(" ", " "), userAuthService).run(null);
        verify(userAuthService, never()).prepareInitialAdmin(any(), any());

        new InitialAdminInitializer(new InitialAdminProperties(" planet01 ", "Admin1234!"), userAuthService).run(null);
        verify(userAuthService).prepareInitialAdmin("planet01", "Admin1234!");
    }

    @Test
    @DisplayName("설정 값을 문자열로 찍어도 비밀번호는 가린다")
    void propertiesHidePassword() {
        assertThat(new InitialAdminProperties("planet01", "Admin1234!").toString())
                .contains("planet01").doesNotContain("Admin1234!");
    }
}
