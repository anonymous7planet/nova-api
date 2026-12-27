package com.nova.anonymousplanet.auth.service;

import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.CurrentPasswordMismatchException;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.user.UserAccountLockedException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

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
 * fileName : UserAccountServiceTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : UserAuthService 내 계정 기능 단위 테스트 (비밀번호 변경, 약관 동의, 사는 곳, 계정 정보)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ExtendWith(MockitoExtension.class)
class UserAccountServiceTest {

    private static final String HASH = "email-hash";

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private AdminAccountLimitService adminAccountLimitService;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private RejoinPolicy rejoinPolicy;
    @Mock private java.time.Clock clock;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private ObjectProvider<LoginProfileProvider> loginProfileProvider;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserAuthService service;

    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = UserEntity.createUser("uuid-7", HASH, "phone-hash", null, "encoded-old", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.registerPrivacy(new com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand.UserPrivacyCommand(
                "enc-email", "enc-phone", null, "enc-name", "enc-city", "hash-city", "enc-district"));
        lenient().when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        lenient().when(encryptionProvider.decrypt(any())).thenAnswer(invocation -> "dec:" + invocation.getArgument(0));
    }

    private static AccountDto.PasswordChangeRequest request(String current, String next) {
        return new AccountDto.PasswordChangeRequest(current, next, next);
    }

    @Test
    @DisplayName("비밀번호 변경: 새 비밀번호 저장 → 모든 기기 로그아웃 → 이 기기에 새 토큰 (이 순서)")
    void changePassword() {
        when(passwordEncoder.matches("Password1!", "encoded-old")).thenReturn(true);
        when(passwordEncoder.matches("NewPassword1!", "encoded-old")).thenReturn(false);
        when(passwordEncoder.encode("NewPassword1!")).thenReturn("encoded-new");
        TokenDto.IssueResponse token = new TokenDto.IssueResponse("access", "Bearer", 900L, "refresh", 1_209_600L);
        when(tokenService.Issue(new TokenDto.IssueRequest(user.getId(), "uuid-7", "phone", UserRoleCode.USER, UserStatusCode.NORMAL))).thenReturn(token);

        UserAuthDto.LoginResponse response = service.changePassword(7L, request("Password1!", "NewPassword1!"), "phone");

        assertThat(user.getPassword()).isEqualTo("encoded-new");
        assertThat(response.tokenInfo()).isSameAs(token);
        assertThat(response.email()).isEqualTo("dec:enc-email");
        InOrder order = inOrder(loginAttemptService, tokenService);
        order.verify(loginAttemptService).checkNotLocked(HASH);
        order.verify(loginAttemptService).recordSuccess(HASH);
        order.verify(tokenService).logoutAll("uuid-7");
        order.verify(tokenService).Issue(any());
    }

    @Test
    @DisplayName("지금 비밀번호가 틀리면 400(AUTH-400-06)이고 실패 횟수를 세며, 비밀번호·세션은 그대로다")
    void wrongCurrentPassword() {
        when(passwordEncoder.matches("Wrong1234!", "encoded-old")).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(7L, request("Wrong1234!", "NewPassword1!"), "phone"))
                .isInstanceOf(CurrentPasswordMismatchException.class);

        assertThat(user.getPassword()).isEqualTo("encoded-old");
        verify(loginAttemptService).recordFailure(HASH);
        verify(tokenService, never()).logoutAll(any());
        verify(tokenService, never()).Issue(any());
    }

    @Test
    @DisplayName("잠긴 계정은 지금 비밀번호를 비교하지 않고 423")
    void locked() {
        doThrow(new UserAccountLockedException()).when(loginAttemptService).checkNotLocked(HASH);

        assertThatThrownBy(() -> service.changePassword(7L, request("Password1!", "NewPassword1!"), "phone"))
                .isInstanceOf(UserAccountLockedException.class);

        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    @DisplayName("새 비밀번호가 지금과 같으면 400(AUTH-400-07)")
    void sameAsOld() {
        when(passwordEncoder.matches("Password1!", "encoded-old")).thenReturn(true);

        assertThatThrownBy(() -> service.changePassword(7L, request("Password1!", "Password1!"), "phone"))
                .isInstanceOf(SameAsOldPasswordException.class);

        assertThat(user.getPassword()).isEqualTo("encoded-old");
        verify(tokenService, never()).logoutAll(any());
    }

    @Test
    @DisplayName("비밀번호가 없는 계정(소셜 가입)은 지금 비밀번호가 틀린 것으로 본다")
    void socialAccount() {
        UserEntity social = UserEntity.createSocialUser("uuid-8", "social-hash", "phone", null, LoginProviderCode.values()[1], UserRoleCode.USER, YesNoCode.NO);
        when(userRepository.findById(8L)).thenReturn(Optional.of(social));

        assertThatThrownBy(() -> service.changePassword(8L, request("Password1!", "NewPassword1!"), "phone"))
                .isInstanceOf(CurrentPasswordMismatchException.class);
        verify(loginAttemptService).recordFailure("social-hash");
    }

    @Test
    @DisplayName("로그인 정보(회원 ID)가 없으면 401")
    void requiresLogin() {
        assertThatThrownBy(() -> service.changePassword(null, request("a", "b"), "phone")).isInstanceOf(NotFoundTokenException.class);
        assertThatThrownBy(() -> service.getAccount(null)).isInstanceOf(NotFoundTokenException.class);
    }

    @Test
    @DisplayName("탈퇴: 비밀번호를 확인하고 상태만 탈퇴로 바꾼 뒤(데이터 유지) 모든 기기를 로그아웃한다")
    void withdraw() {
        when(passwordEncoder.matches("Password1!", "encoded-old")).thenReturn(true);
        java.time.Instant now = java.time.Instant.parse("2026-12-22T03:00:00Z");
        when(clock.instant()).thenReturn(now);
        when(clock.getZone()).thenReturn(java.time.ZoneOffset.UTC);

        service.withdraw(7L, new AccountDto.WithdrawRequest("Password1!", "좋은 인연"));

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
        assertThat(user.getIsActive()).isEqualTo(YesNoCode.NO);
        assertThat(user.getWithdrawnAt()).isEqualTo(java.time.LocalDateTime.of(2026, 12, 22, 3, 0));
        assertThat(user.getPrivacy().getEmail()).as("데이터는 지우지 않는다").isEqualTo("enc-email");
        verify(tokenService).logoutAll("uuid-7");
    }

    private UserEntity admin(UserRoleCode role) {
        UserEntity admin = UserEntity.createAdminUser("admin-uuid", "planet01", "encoded-admin", role);
        when(userRepository.findById(9L)).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("Password1!", "encoded-admin")).thenReturn(true);
        return admin;
    }

    @Test
    @DisplayName("탈퇴: 마지막 남은 최고관리자는 409(AUTH-409-04)이고 탈퇴하지 않는다")
    void lastAdminCannotWithdraw() {
        UserEntity admin = admin(UserRoleCode.SYSTEM);
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException()).when(adminAccountLimitService).checkNotLastSuperAdmin();

        assertThatThrownBy(() -> service.withdraw(9L, new AccountDto.WithdrawRequest("Password1!", null)))
                .isInstanceOf(com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException.class);

        assertThat(admin.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        verify(tokenService, never()).logoutAll(any());
    }

    @Test
    @DisplayName("관리자의 비밀번호 실패는 로그인과 같은 아이디 기준으로 센다")
    void adminFailureUsesLoginId() {
        UserEntity admin = UserEntity.createAdminUser("admin-uuid", "planet01", "encoded-admin", UserRoleCode.SYSTEM);
        when(userRepository.findById(9L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.changePassword(9L, request("Wrong1234!", "NewPassword1!"), "pc"))
                .isInstanceOf(CurrentPasswordMismatchException.class);

        verify(loginAttemptService).checkNotLocked("admin:planet01");
        verify(loginAttemptService).recordFailure("admin:planet01");
    }

    @Test
    @DisplayName("탈퇴: 최고관리자가 둘 이상이면 탈퇴할 수 있고, MANAGER 는 개수를 보지 않는다")
    void adminCanWithdrawWhenOthersExist() {
        when(clock.instant()).thenReturn(java.time.Instant.parse("2026-12-22T03:00:00Z"));
        when(clock.getZone()).thenReturn(java.time.ZoneOffset.UTC);
        UserEntity admin = admin(UserRoleCode.SYSTEM);

        service.withdraw(9L, new AccountDto.WithdrawRequest("Password1!", null));
        assertThat(admin.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);

        UserEntity manager = admin(UserRoleCode.MANAGER);
        service.withdraw(9L, new AccountDto.WithdrawRequest("Password1!", null));
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
        verify(adminAccountLimitService, org.mockito.Mockito.times(1)).checkNotLastSuperAdmin();
    }

    @Test
    @DisplayName("탈퇴: 비밀번호가 틀리면 400(AUTH-400-06)이고 실패 횟수를 세며 탈퇴하지 않는다")
    void withdrawWrongPassword() {
        when(passwordEncoder.matches("Wrong1234!", "encoded-old")).thenReturn(false);

        assertThatThrownBy(() -> service.withdraw(7L, new AccountDto.WithdrawRequest("Wrong1234!", null)))
                .isInstanceOf(CurrentPasswordMismatchException.class);

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        verify(loginAttemptService).recordFailure(HASH);
        verify(tokenService, never()).logoutAll(any());
    }

    @Test
    @DisplayName("탈퇴: 잠긴 계정은 비밀번호를 비교하지 않고 423")
    void withdrawLocked() {
        doThrow(new UserAccountLockedException()).when(loginAttemptService).checkNotLocked(HASH);

        assertThatThrownBy(() -> service.withdraw(7L, new AccountDto.WithdrawRequest("Password1!", null)))
                .isInstanceOf(UserAccountLockedException.class);
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    @DisplayName("선택 약관 동의만 바뀌고 필수 약관은 그대로다")
    void updateAgreements() {
        AccountDto.AgreementsResponse result = service.updateAgreements(7L, new AccountDto.AgreementsUpdateRequest(YesNoCode.YES, YesNoCode.YES));

        assertThat(result).isEqualTo(new AccountDto.AgreementsResponse(YesNoCode.YES, YesNoCode.YES, YesNoCode.YES, YesNoCode.YES));
        assertThat(user.getIsLocationAgreed()).isEqualTo(YesNoCode.YES);
        assertThat(user.getIsMarketingAgreed()).isEqualTo(YesNoCode.YES);
    }

    @Test
    @DisplayName("사는 곳은 암호화해서 저장한다")
    void changeAddress() {
        when(encryptionProvider.encrypt("부산")).thenReturn("enc-busan");
        when(encryptionProvider.encrypt("해운대구")).thenReturn("enc-haeundae");
        when(encryptionProvider.hashForSearch("부산")).thenReturn("hash-busan");

        service.changeAddress(7L, "부산", "해운대구");

        UserPrivacyEntity privacy = user.getPrivacy();
        assertThat(privacy.getCity()).isEqualTo("enc-busan");
        assertThat(privacy.getCityHash()).as("관리자가 사는 곳으로 찾는 값도 바뀐다").isEqualTo("hash-busan");
        assertThat(privacy.getDistrict()).isEqualTo("enc-haeundae");
    }

    @Test
    @DisplayName("계정 정보는 복호화해서 준다")
    void getAccount() {
        AccountDto.AccountResponse account = service.getAccount(7L);

        assertThat(account.email()).isEqualTo("dec:enc-email");
        assertThat(account.phoneNumber()).isEqualTo("dec:enc-phone");
        assertThat(account.city()).isEqualTo("dec:enc-city");
        assertThat(account.agreements().isTermsAgreed()).isEqualTo(YesNoCode.YES);
    }
}
