package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminAccountServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 목록 조회와 사용 중지·다시 사용 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ExtendWith(MockitoExtension.class)
class AdminAccountServiceTest {

    private static final UserInfo SUPER = operator(UserRoleCode.SYSTEM, "super-uuid");

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private AdminAccountLimitService adminAccountLimitService;
    @Mock private EncryptionProvider encryptionProvider;

    @InjectMocks
    private AdminAccountService service;

    private UserEntity manager;

    @BeforeEach
    void setUp() {
        manager = UserEntity.createAdminUser("manager-uuid", "planet02", "encoded", UserRoleCode.MANAGER);
        lenient().when(userRepository.findByLoginId("planet02")).thenReturn(Optional.of(manager));
    }

    private static UserInfo operator(UserRoleCode role, String uuid) {
        return new UserInfo(1L, uuid, role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("목록: 탈퇴를 뺀 관리자 권한 계정을 복호화한 이름, 상태, 초기 비밀번호 사용 여부와 함께 돌려준다")
    void list() {
        manager.registerPrivacy(new UserAuthCommand.UserPrivacyCommand("e", "p", null, "enc-name", "hash-name", "c", null, "d"));
        manager.assignInitialPassword("encoded");
        when(encryptionProvider.decrypt("enc-name")).thenReturn("김매니저");
        when(userRepository.findAllByRoleInAndStatusNotOrderById(UserAuthService.ADMIN_ROLES, UserStatusCode.WITHDRAWN)).thenReturn(List.of(manager));

        assertThat(service.getAccounts(SUPER)).containsExactly(new AdminAccountDto.AccountResponse(
                "manager-uuid", "planet02", "김매니저", UserRoleCode.MANAGER, UserStatusCode.NORMAL, true, null, null));
    }

    @Test
    @DisplayName("사용 중지하면 정지 상태가 되고 모든 기기가 로그아웃되며, 다시 사용하면 비밀번호 그대로 정상이 된다")
    void suspendAndResume() {
        service.suspend(SUPER, "PLANET02");

        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(manager.getStatus().isLoginAllowed()).isFalse();
        assertThat(manager.getIsActive()).isEqualTo(YesNoCode.NO);
        verify(tokenService).logoutAll("manager-uuid");

        service.resume(SUPER, "planet02");

        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(manager.getIsActive()).isEqualTo(YesNoCode.YES);
        assertThat(manager.getPassword()).isEqualTo("encoded");
    }

    @Test
    @DisplayName("다시 사용: 자리가 없으면 409이고 중지 상태로 남는다. 이미 사용 중이면 자리를 확인하지 않는다")
    void resumeNeedsSeat() {
        service.resume(SUPER, "planet02");
        verify(adminAccountLimitService, never()).checkSeat(any());

        service.suspend(SUPER, "planet02");
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException())
                .when(adminAccountLimitService).checkSeat(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.resume(SUPER, "planet02"))
                .isInstanceOf(com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException.class);
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
    }

    @Test
    @DisplayName("최고관리자가 아니면 모두 403이고 조회도 하지 않는다")
    void onlySuperAdmin() {
        for (UserInfo operator : new UserInfo[]{operator(UserRoleCode.ADMIN, "other"), operator(UserRoleCode.MANAGER, "other"), operator(UserRoleCode.ANALYST, "other"), null}) {
            assertThatThrownBy(() -> service.getAccounts(operator)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.suspend(operator, "planet02")).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.resume(operator, "planet02")).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.changeRole(operator, "planet02", UserRoleCode.SYSTEM)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.delete(operator, "planet02")).isInstanceOf(ForbiddenException.class);
        }
        verifyNoInteractions(userRepository, tokenService);
    }

    @Test
    @DisplayName("권한 변경: 자리를 확인하고 권한을 바꾼 뒤 모든 기기를 로그아웃한다. 같은 권한이면 아무것도 하지 않는다")
    void changeRole() {
        service.changeRole(SUPER, "planet02", UserRoleCode.MANAGER);
        verify(adminAccountLimitService, never()).checkSeat(any());
        verify(tokenService, never()).logoutAll(any());

        service.changeRole(SUPER, "PLANET02", UserRoleCode.ADMIN);
        assertThat(manager.getRole()).isEqualTo(UserRoleCode.ADMIN);
        assertThat(manager.getPassword()).isEqualTo("encoded");
        verify(adminAccountLimitService).checkSeat(UserRoleCode.ADMIN);
        verify(tokenService).logoutAll("manager-uuid");
    }

    @Test
    @DisplayName("권한 변경: 자리가 없으면 409이고 권한·세션은 그대로다. 사용 중지한 관리자는 자리를 확인하지 않는다")
    void changeRoleNeedsSeat() {
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException())
                .when(adminAccountLimitService).checkSeat(UserRoleCode.SYSTEM);
        assertThatThrownBy(() -> service.changeRole(SUPER, "planet02", UserRoleCode.SYSTEM))
                .isInstanceOf(com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException.class);
        assertThat(manager.getRole()).isEqualTo(UserRoleCode.MANAGER);
        verify(tokenService, never()).logoutAll(any());

        manager.suspend(null, LocalDateTime.of(2026, 12, 24, 0, 0));
        service.changeRole(SUPER, "planet02", UserRoleCode.SYSTEM);
        assertThat(manager.getRole()).isEqualTo(UserRoleCode.SYSTEM);
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.SUSPENDED);
    }

    @Test
    @DisplayName("삭제하면 탈퇴 상태가 되고 모든 기기가 로그아웃되며, 다시 삭제하면 404")
    void delete() {
        service.delete(SUPER, "planet02");
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
        assertThat(manager.getWithdrawnAt()).isNotNull();
        verify(tokenService).logoutAll("manager-uuid");
        assertThatThrownBy(() -> service.delete(SUPER, "planet02")).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("마지막 최고관리자는 권한 변경·삭제·사용 중지 모두 409. 이미 사용 중지한 최고관리자는 확인하지 않는다")
    void lastSuperAdminRemains() {
        manager.changeRole(UserRoleCode.SYSTEM);
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException())
                .when(adminAccountLimitService).checkNotLastSuperAdmin();
        for (org.assertj.core.api.ThrowableAssert.ThrowingCallable action : List.<org.assertj.core.api.ThrowableAssert.ThrowingCallable>of(
                () -> service.changeRole(SUPER, "planet02", UserRoleCode.ADMIN),
                () -> service.delete(SUPER, "planet02"),
                () -> service.suspend(SUPER, "planet02"))) {
            assertThatThrownBy(action).isInstanceOf(com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException.class);
        }
        assertThat(manager.getRole()).isEqualTo(UserRoleCode.SYSTEM);
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        verify(tokenService, never()).logoutAll(any());

        manager.suspend(null, LocalDateTime.of(2026, 12, 24, 0, 0));
        service.delete(SUPER, "planet02");
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
    }

    @Test
    @DisplayName("본인 계정은 403, 없거나 탈퇴한 관리자는 404이고 상태를 바꾸지 않는다")
    void rejected() {
        assertThatThrownBy(() -> service.suspend(operator(UserRoleCode.SYSTEM, "manager-uuid"), "planet02")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeRole(operator(UserRoleCode.SYSTEM, "manager-uuid"), "planet02", UserRoleCode.ADMIN)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(operator(UserRoleCode.SYSTEM, "manager-uuid"), "planet02")).isInstanceOf(ForbiddenException.class);
        assertThat(manager.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThatThrownBy(() -> service.suspend(SUPER, "nobody01")).isInstanceOf(UserNotFoundException.class);

        manager.withdraw(LocalDateTime.of(2026, 12, 24, 0, 0));
        assertThatThrownBy(() -> service.resume(SUPER, "planet02")).isInstanceOf(UserNotFoundException.class);
        assertThat(manager.getStatus()).as("탈퇴한 계정을 되살리지 않는다").isEqualTo(UserStatusCode.WITHDRAWN);
        verify(tokenService, never()).logoutAll(any());
    }
}
