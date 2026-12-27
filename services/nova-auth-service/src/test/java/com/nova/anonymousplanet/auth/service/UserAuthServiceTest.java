package com.nova.anonymousplanet.auth.service;

import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.auth.LoginFailedException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.UserAccountLockedException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * UserAuthService.login 단위 테스트
 */
@ExtendWith(MockitoExtension.class)
class UserAuthServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String PASSWORD = "Password1!";
    private static final String DEVICE_ID = "device-1";
    private static final String EMAIL_HASH = "email-hash";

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
    private UserAuthService userAuthService;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = mock(UserEntity.class);
        lenient().when(user.getId()).thenReturn(10L);
        lenient().when(user.getUuid()).thenReturn("user-uuid");
        lenient().when(user.getPassword()).thenReturn("encoded");
        lenient().when(user.getRole()).thenReturn(UserRoleCode.USER);
        lenient().when(user.getStatus()).thenReturn(UserStatusCode.NORMAL);
        lenient().when(encryptionProvider.hashForSearch(EMAIL)).thenReturn(EMAIL_HASH);
    }

    private static UserAuthDto.LoginRequest request() {
        return new UserAuthDto.LoginRequest(EMAIL, PASSWORD, null);
    }

    private static UserAuthDto.AdminLoginRequest adminRequest() {
        return new UserAuthDto.AdminLoginRequest("Planet01", PASSWORD);
    }

    private static TokenDto.IssueResponse token() {
        return new TokenDto.IssueResponse("access", "Bearer", 900L, "refresh", 1_209_600L);
    }

    @Test
    @DisplayName("로그인에 성공하면 이메일, 복호화한 이름, 성별, 토큰 정보를 돌려준다")
    void loginSuccess() {
        UserPrivacyEntity privacy = mock(UserPrivacyEntity.class);
        when(privacy.getName()).thenReturn("encrypted-name");
        LoginProfileProvider profileProvider = mock(LoginProfileProvider.class);
        when(profileProvider.findGender(10L)).thenReturn(GenderCode.values()[0]);
        when(loginProfileProvider.getIfAvailable()).thenReturn(profileProvider);
        when(user.getPrivacy()).thenReturn(privacy);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);
        when(encryptionProvider.decrypt("encrypted-name")).thenReturn("홍길동");
        TokenDto.IssueResponse token = token();
        when(tokenService.Issue(new TokenDto.IssueRequest(10L, "user-uuid", DEVICE_ID, UserRoleCode.USER, UserStatusCode.NORMAL)))
                .thenReturn(token);

        UserAuthDto.LoginResponse response = userAuthService.login(request(), DEVICE_ID);

        assertEquals(EMAIL, response.email());
        assertEquals("홍길동", response.name());
        assertEquals(GenderCode.values()[0], response.gender());
        assertSame(token, response.tokenInfo());
        verify(user).updateLastLogin();
        var order = inOrder(loginAttemptService);
        order.verify(loginAttemptService).checkNotLocked(EMAIL_HASH);
        order.verify(loginAttemptService).recordSuccess(EMAIL_HASH);
        verify(loginAttemptService, never()).recordFailure(any());
    }

    @Test
    @DisplayName("개인정보가 없고 프로필을 주는 쪽(예시 member)이 없어도 로그인되고, 이름·성별을 비워서 돌려준다")
    void loginWithoutPrivacyAndProfile() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);
        when(tokenService.Issue(any())).thenReturn(token());

        UserAuthDto.LoginResponse response = userAuthService.login(request(), DEVICE_ID);

        assertNull(response.name());
        assertNull(response.gender());
        assertEquals(EMAIL, response.email());
    }

    @Test
    @DisplayName("회원이 없어도 가짜 해시와 비밀번호를 비교하고(응답 시간 맞추기) 실패 횟수를 센 뒤 LOGIN_FAILED")
    void userNotFound() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");

        LoginFailedException e = assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));

        assertEquals(AuthErrorCode.LOGIN_FAILED, e.getErrorCode());
        verify(passwordEncoder).matches(PASSWORD, "dummy-hash");
        verify(loginAttemptService).recordFailure(EMAIL_HASH);
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("가짜 해시는 처음 한 번만 만든다")
    void dummyHashIsCreatedOnce() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");

        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));

        verify(passwordEncoder, org.mockito.Mockito.times(1)).encode(any());
        verify(passwordEncoder, org.mockito.Mockito.times(2)).matches(PASSWORD, "dummy-hash");
    }

    @Test
    @DisplayName("비밀번호가 없는 계정(소셜 가입)은 가짜 해시와 비교하고 LOGIN_FAILED")
    void accountWithoutPassword() {
        when(user.getPassword()).thenReturn(null);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");
        lenient().when(passwordEncoder.matches(PASSWORD, "dummy-hash")).thenReturn(true);

        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));

        verify(loginAttemptService).recordFailure(EMAIL_HASH);
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("잠긴 이메일이면 423이고, 회원 조회·비밀번호 비교를 하지 않는다")
    void lockedAccount() {
        doThrow(new UserAccountLockedException()).when(loginAttemptService).checkNotLocked(EMAIL_HASH);

        UserAccountLockedException e = assertThrows(UserAccountLockedException.class, () -> userAuthService.login(request(), DEVICE_ID));

        assertEquals(AuthErrorCode.ACCOUNT_LOCKED, e.getErrorCode());
        verify(userRepository, never()).findByEmailHash(any());
        verify(passwordEncoder, never()).matches(any(), any());
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("토큰 발급에 실패하면 마지막 로그인 일시를 갱신하지 않는다")
    void tokenIssueFailedDoesNotUpdateLastLogin() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);
        when(tokenService.Issue(any())).thenThrow(new IllegalStateException("redis down"));

        assertThrows(IllegalStateException.class, () -> userAuthService.login(request(), DEVICE_ID));
        verify(user, never()).updateLastLogin();
    }

    @Test
    @DisplayName("비밀번호가 틀리면 LOGIN_FAILED이고 토큰을 발급하지 않는다")
    void wrongPassword() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(false);

        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        verify(tokenService, never()).Issue(any());
        verify(user, never()).updateLastLogin();
        verify(loginAttemptService).recordFailure(EMAIL_HASH);
        verify(loginAttemptService, never()).recordSuccess(any());
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "{0}")
    @org.junit.jupiter.params.provider.EnumSource(value = UserRoleCode.class, names = {"SYSTEM", "ADMIN", "MANAGER"})
    @DisplayName("일반 로그인은 관리자 권한 계정을 받지 않는다 (비밀번호가 맞아도 같은 LOGIN_FAILED)")
    void userLoginRejectsAdmins(UserRoleCode role) {
        when(user.getRole()).thenReturn(role);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);

        LoginFailedException e = assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));

        assertEquals(AuthErrorCode.LOGIN_FAILED, e.getErrorCode());
        verify(tokenService, never()).Issue(any());
    }

    @org.junit.jupiter.params.ParameterizedTest(name = "{0}")
    @org.junit.jupiter.params.provider.EnumSource(value = UserRoleCode.class, names = {"SYSTEM", "ADMIN", "MANAGER"})
    @DisplayName("관리자 로그인은 관리자 권한(SYSTEM·ADMIN·MANAGER) 계정을 받는다")
    void adminLoginAcceptsAdmins(UserRoleCode role) {
        when(user.getRole()).thenReturn(role);
        when(user.getLoginId()).thenReturn("planet01");
        when(userRepository.findByLoginId("planet01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);
        TokenDto.IssueResponse token = token();
        when(tokenService.Issue(any())).thenReturn(token);

        UserAuthDto.AdminLoginResponse response = userAuthService.loginAdmin(adminRequest(), DEVICE_ID);

        assertEquals("planet01", response.loginId(), "대문자로 보내도 소문자로 찾는다");
        assertSame(token, response.tokenInfo());
        verify(user).updateLastLogin();
        verify(loginAttemptService).recordSuccess("admin:planet01");
        verify(userRepository, never()).findByEmailHash(any());
    }

    @Test
    @DisplayName("관리자 로그인은 일반 회원(USER)을 받지 않는다")
    void adminLoginRejectsUser() {
        when(userRepository.findByLoginId("planet01")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);

        assertThrows(LoginFailedException.class, () -> userAuthService.loginAdmin(adminRequest(), DEVICE_ID));
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("없는 관리자 아이디도 가짜 해시와 비교하고, 실패는 소문자 아이디 기준으로 센다")
    void adminLoginUnknownId() {
        when(userRepository.findByLoginId("planet01")).thenReturn(Optional.empty());
        when(passwordEncoder.encode(any())).thenReturn("dummy-hash");

        assertThrows(LoginFailedException.class, () -> userAuthService.loginAdmin(adminRequest(), DEVICE_ID));

        verify(passwordEncoder).matches(PASSWORD, "dummy-hash");
        verify(loginAttemptService).recordFailure("admin:planet01");
    }

    @Test
    @DisplayName("탈퇴한 회원은 비밀번호가 맞으면 410(AUTH-410-01), 틀리면 다른 실패와 같은 LOGIN_FAILED")
    void withdrawnMember() {
        when(user.getStatus()).thenReturn(UserStatusCode.WITHDRAWN);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true, false);

        assertThrows(com.nova.anonymousplanet.auth.exception.user.UserWithdrawnException.class, () -> userAuthService.login(request(), DEVICE_ID));
        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("정지 회원: 비밀번호가 맞을 때만 정지라고 알려 주고(403), 틀리면 LOGIN_FAILED. 토큰은 발급하지 않는다")
    void loginSuspended() {
        when(user.getStatus()).thenReturn(UserStatusCode.SUSPENDED);
        when(user.getRole()).thenReturn(UserRoleCode.USER);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true, false);

        assertThrows(com.nova.anonymousplanet.auth.exception.user.UserSuspendedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("기간 정지: 끝나기 전에는 종료일과 사유를 알려 주고(AUTH-403-06), 끝났으면 풀고 로그인한다")
    void loginAfterSuspensionEnds() {
        java.time.LocalDateTime until = java.time.LocalDateTime.of(2027, 1, 9, 10, 0);
        UserEntity member = UserEntity.builder().id(10L).uuid("user-uuid").password("encoded").role(UserRoleCode.USER)
                .privacy(mock(UserPrivacyEntity.class)).build();
        member.suspendUntil("욕설·비속어", until.minusDays(15), until);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(member));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);
        when(clock.getZone()).thenReturn(java.time.ZoneOffset.UTC);
        when(clock.instant()).thenReturn(until.minusSeconds(1).toInstant(java.time.ZoneOffset.UTC), until.toInstant(java.time.ZoneOffset.UTC));

        var suspended = assertThrows(com.nova.anonymousplanet.auth.exception.user.UserSuspendedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        assertEquals("AUTH-403-06", suspended.getErrorCode().getCode());
        assertEquals("2027-01-09 10:00까지 이용이 정지된 회원입니다. 사유: 욕설·비속어", suspended.getUserMessage());

        when(tokenService.Issue(any())).thenReturn(token());
        userAuthService.login(request(), DEVICE_ID);
        assertEquals(UserStatusCode.NORMAL, member.getStatus());
        org.junit.jupiter.api.Assertions.assertNull(member.getSuspendedUntil());
    }

    @Test
    @DisplayName("정지한 관리자 계정이 일반 로그인에 오면 정지라고 알려 주지 않는다 (LOGIN_FAILED)")
    void loginSuspendedAdmin() {
        when(user.getStatus()).thenReturn(UserStatusCode.SUSPENDED);
        when(user.getRole()).thenReturn(UserRoleCode.MANAGER);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);

        assertThrows(LoginFailedException.class, () -> userAuthService.login(request(), DEVICE_ID));
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("승인 대기 회원도 로그인되고, 토큰에 대기 상태를 담는다 (사진·프로필을 올려 심사받을 수 있게)")
    void loginWaitingMember() {
        when(user.getStatus()).thenReturn(UserStatusCode.PENDING);
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, "encoded")).thenReturn(true);

        userAuthService.login(request(), DEVICE_ID);

        verify(tokenService).Issue(new TokenDto.IssueRequest(10L, "user-uuid", DEVICE_ID, UserRoleCode.USER, UserStatusCode.PENDING));
    }

    @Test
    @DisplayName("이메일 중복 검사는 저장된 email_hash와 같은 해시로 조회하고, 있으면 DuplicateEmailException")
    void existsEmailDuplicate() {
        when(userRepository.existsByEmailHash(EMAIL_HASH)).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> userAuthService.existsEmail(EMAIL));
        verify(encryptionProvider, never()).encrypt(any());
    }

    @Test
    @DisplayName("이메일 해시로 조회해서 없으면 통과한다")
    void existsEmailAvailable() {
        when(userRepository.existsByEmailHash(EMAIL_HASH)).thenReturn(false);

        assertDoesNotThrow(() -> userAuthService.existsEmail(EMAIL));
    }

    @Test
    @DisplayName("가입 가능 검사: 없는 이메일은 통과, 쓰고 있는 이메일은 409, 탈퇴한 이메일은 재가입 정책을 따른다")
    void checkEmailAvailable() {
        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> userAuthService.checkEmailAvailable(EMAIL));

        when(userRepository.findByEmailHash(EMAIL_HASH)).thenReturn(Optional.of(user));
        when(user.getStatus()).thenReturn(UserStatusCode.SUSPENDED);
        assertThrows(DuplicateEmailException.class, () -> userAuthService.checkEmailAvailable(EMAIL));
        verify(rejoinPolicy, never()).checkCanRejoin(any());

        when(user.getStatus()).thenReturn(UserStatusCode.WITHDRAWN);
        assertDoesNotThrow(() -> userAuthService.checkEmailAvailable(EMAIL));
        verify(rejoinPolicy).checkCanRejoin(user);
    }
}
