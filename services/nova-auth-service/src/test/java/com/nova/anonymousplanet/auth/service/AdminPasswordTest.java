package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.auth.LoginFailedException;
import com.nova.anonymousplanet.auth.exception.user.PasswordChangeRequiredException;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.user.UserAccountLockedException;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminPasswordTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 초기 비밀번호 강제 변경과 비밀번호 초기화 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ExtendWith(MockitoExtension.class)
class AdminPasswordTest {

    private static final String INITIAL = "Initial1!pass";
    private static final String KEY = "admin:planet02";

    @Mock private UserRepository userRepository;
    @Mock private org.springframework.context.ApplicationEventPublisher eventPublisher;
    @Mock private TokenService tokenService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;

    @InjectMocks
    private UserAuthService service;

    private UserEntity manager;

    @BeforeEach
    void setUp() {
        manager = UserEntity.createAdminUser("manager-uuid", "planet02", "old", UserRoleCode.MANAGER);
        manager.assignInitialPassword("encoded:" + INITIAL);
        lenient().when(userRepository.findByLoginId("planet02")).thenReturn(Optional.of(manager));
        lenient().when(passwordEncoder.encode(any())).thenAnswer(i -> "encoded:" + i.getArgument(0));
        lenient().when(passwordEncoder.matches(any(), any())).thenAnswer(i -> ("encoded:" + i.getArgument(0)).equals(i.getArgument(1)));
    }

    private static UserInfo operator(UserRoleCode role, String uuid) {
        return new UserInfo(1L, uuid, role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    private static UserAuthDto.AdminPasswordChangeRequest change(String current, String next) {
        return new UserAuthDto.AdminPasswordChangeRequest("Planet02", current, next, next);
    }

    @Test
    @DisplayName("초기 비밀번호로 로그인하면 403(AUTH-403-05)이고 토큰을 주지 않는다. 비밀번호가 틀리면 다른 실패와 같다")
    void loginRequiresChange() {
        assertThatThrownBy(() -> service.loginAdmin(new UserAuthDto.AdminLoginRequest("planet02", INITIAL), "pc")).isInstanceOf(PasswordChangeRequiredException.class);
        assertThatThrownBy(() -> service.loginAdmin(new UserAuthDto.AdminLoginRequest("planet02", "Wrong1234!"), "pc")).isInstanceOf(LoginFailedException.class);
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("비밀번호를 바꾸면 바로 로그인되고, 다음부터는 새 비밀번호로 그냥 로그인된다")
    void changesAndLogsIn() {
        TokenDto.IssueResponse token = new TokenDto.IssueResponse("access", "Bearer", 900L, "refresh", 1_209_600L);
        when(tokenService.Issue(any())).thenReturn(token);

        UserAuthDto.AdminLoginResponse response = service.changeAdminPasswordAndLogin(change(INITIAL, "NewPassword1!"), "pc");

        assertThat(response.loginId()).isEqualTo("planet02");
        assertThat(response.tokenInfo()).isSameAs(token);
        assertThat(manager.getPassword()).isEqualTo("encoded:NewPassword1!");
        assertThat(manager.isPasswordChangeNeeded()).isFalse();
        InOrder order = inOrder(tokenService);
        order.verify(tokenService).logoutAll("manager-uuid");
        order.verify(tokenService).Issue(any());
        assertThat(service.loginAdmin(new UserAuthDto.AdminLoginRequest("planet02", "NewPassword1!"), "pc").tokenInfo()).isSameAs(token);
    }

    @Test
    @DisplayName("지금 비밀번호가 틀리면 실패 횟수를 세고, 새 비밀번호가 같거나 잠겨 있으면 바꾸지 않는다")
    void changeRejected() {
        assertThatThrownBy(() -> service.changeAdminPasswordAndLogin(change("Wrong1234!", "NewPassword1!"), "pc")).isInstanceOf(LoginFailedException.class);
        verify(loginAttemptService).recordFailure(KEY);
        assertThatThrownBy(() -> service.changeAdminPasswordAndLogin(change(INITIAL, INITIAL), "pc")).isInstanceOf(SameAsOldPasswordException.class);
        doThrow(new UserAccountLockedException()).when(loginAttemptService).checkNotLocked(KEY);
        assertThatThrownBy(() -> service.changeAdminPasswordAndLogin(change(INITIAL, "NewPassword1!"), "pc")).isInstanceOf(UserAccountLockedException.class);

        assertThat(manager.isPasswordChangeNeeded()).isTrue();
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("ADMIN 이 초기화하면 새 초기 비밀번호를 주고, 모든 기기를 로그아웃하고, 잠금을 푼다")
    void reset() {
        manager.changePassword("encoded:Forgotten1!");

        AdminAccountDto.PasswordResetResponse response = service.resetAdminPassword(operator(UserRoleCode.SYSTEM, "super-uuid"), "PLANET02");

        assertThat(response.loginId()).isEqualTo("planet02");
        assertThat(RegexUtils.isValidPassword(response.initialPassword())).isTrue();
        assertThat(response.toString()).doesNotContain(response.initialPassword());
        assertThat(manager.getPassword()).isEqualTo("encoded:" + response.initialPassword());
        assertThat(manager.isPasswordChangeNeeded()).isTrue();
        verify(tokenService).logoutAll("manager-uuid");
        verify(loginAttemptService).unlock(KEY);
    }

    @Test
    @DisplayName("MANAGER 이거나 본인 계정이면 403, 없거나 탈퇴한 관리자면 404이고 바꾸지 않는다")
    void resetRejected() {
        assertThatThrownBy(() -> service.resetAdminPassword(operator(UserRoleCode.MANAGER, "other"), "planet02")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resetAdminPassword(null, "planet02")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resetAdminPassword(operator(UserRoleCode.SYSTEM, "manager-uuid"), "planet02")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.resetAdminPassword(operator(UserRoleCode.SYSTEM, "super-uuid"), "nobody01")).isInstanceOf(UserNotFoundException.class);
        manager.withdraw(LocalDateTime.of(2026, 12, 24, 0, 0));
        assertThatThrownBy(() -> service.resetAdminPassword(operator(UserRoleCode.SYSTEM, "super-uuid"), "planet02")).isInstanceOf(UserNotFoundException.class);

        assertThat(manager.getPassword()).isEqualTo("encoded:" + INITIAL);
        verify(tokenService, never()).logoutAll(any());
    }
}
