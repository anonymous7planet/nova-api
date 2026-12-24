package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminAccountService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 목록 조회, 사용 중지·다시 사용, 권한 변경, 삭제. 최고관리자(SYSTEM)만 할 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAccountService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final AdminAccountLimitService adminAccountLimitService;
    private final EncryptionProvider encryptionProvider;

    /** 탈퇴하지 않은 관리자 전체. 관리자는 수가 적어 페이지를 나누지 않는다 */
    @Transactional(readOnly = true)
    public List<AdminAccountDto.AccountResponse> getAccounts(UserInfo operator) {
        AdminPermissions.requireSuperAdmin(operator);
        return userRepository.findAllByRoleInAndStatusNotOrderById(UserAuthService.ADMIN_ROLES, UserStatusCode.WITHDRAWN).stream()
                .map(this::toResponse)
                .toList();
    }

    /** 사용 중지: 로그인을 막고 모든 기기를 바로 로그아웃한다. 이미 중지한 계정이면 로그아웃만 다시 한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void suspend(UserInfo operator, String loginId) {
        UserEntity target = findOther(operator, loginId);
        checkSuperAdminRemains(target);
        AdminActivityContext.change("상태", target.getStatus().getDesc(), UserStatusCode.SUSPENDED.getDesc());
        target.suspend(null, LocalDateTime.now());
        tokenService.logoutAll(target.getUuid());
        log.info("관리자 사용 중지 userUuid={}, operatorUuid={}", target.getUuid(), operator.userUuid());
    }

    /** 다시 사용: 비밀번호는 쓰던 그대로다. 사용 중지한 동안 자리가 찼으면 409. 중지한 계정이 아니면 아무것도 바꾸지 않는다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void resume(UserInfo operator, String loginId) {
        UserEntity target = findOther(operator, loginId);
        if (target.getStatus() != UserStatusCode.SUSPENDED) {
            return;
        }
        adminAccountLimitService.checkSeat(target.getRole());
        AdminActivityContext.change("상태", target.getStatus().getDesc(), UserStatusCode.NORMAL.getDesc());
        target.resume();
        log.info("관리자 다시 사용 userUuid={}, operatorUuid={}", target.getUuid(), operator.userUuid());
    }

    /**
     * 권한 변경: 토큰에 예전 권한이 들어 있으므로 모든 기기를 로그아웃한다. 같은 권한이면 아무것도 바꾸지 않는다.
     * 사용 중지한 관리자는 인원에 들어가지 않으므로 자리를 확인하지 않는다 (다시 사용할 때 확인한다).
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void changeRole(UserInfo operator, String loginId, UserRoleCode role) {
        UserEntity target = findOther(operator, loginId);
        UserRoleCode before = target.getRole();
        if (before == role) {
            return;
        }
        checkSuperAdminRemains(target);
        if (target.getStatus() == UserStatusCode.NORMAL) {
            adminAccountLimitService.checkSeat(role);
        }
        AdminActivityContext.change("권한", before.getCode(), role.getCode());
        target.changeRole(role);
        tokenService.logoutAll(target.getUuid());
        log.info("관리자 권한 변경 userUuid={}, before={}, after={}, operatorUuid={}", target.getUuid(), before, role, operator.userUuid());
    }

    /** 삭제: 활동 기록의 주인을 알 수 있게 줄은 남기고 탈퇴 상태로 바꾼다. 되돌릴 수 없고 아이디도 다시 쓸 수 없다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(UserInfo operator, String loginId) {
        UserEntity target = findOther(operator, loginId);
        checkSuperAdminRemains(target);
        AdminActivityContext.change("상태", target.getStatus().getDesc(), UserStatusCode.WITHDRAWN.getDesc());
        target.withdraw(LocalDateTime.now());
        tokenService.logoutAll(target.getUuid());
        log.info("관리자 삭제 userUuid={}, operatorUuid={}", target.getUuid(), operator.userUuid());
    }

    /** 사용 중인 최고관리자를 줄일 때만 확인한다 */
    private void checkSuperAdminRemains(UserEntity target) {
        if (target.getRole() == UserRoleCode.SYSTEM && target.getStatus() == UserStatusCode.NORMAL) {
            adminAccountLimitService.checkNotLastSuperAdmin();
        }
    }

    /** 본인 계정은 403 (스스로 막아 관리자 화면에 못 들어가는 일을 막는다), 없거나 탈퇴한 관리자는 404 */
    private UserEntity findOther(UserInfo operator, String loginId) {
        AdminPermissions.requireSuperAdmin(operator);
        adminAccountLimitService.lock();
        UserEntity target = userRepository.findByLoginId(UserAuthService.normalizeLoginId(loginId))
                .filter(user -> user.getStatus() != UserStatusCode.WITHDRAWN)
                .orElseThrow(UserNotFoundException::new);
        if (target.getUuid().equals(operator.userUuid())) {
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }
        return target;
    }

    private AdminAccountDto.AccountResponse toResponse(UserEntity admin) {
        String name = admin.getPrivacy() != null ? encryptionProvider.decrypt(admin.getPrivacy().getName()) : null;
        return new AdminAccountDto.AccountResponse(admin.getUuid(), admin.getLoginId(), name, admin.getRole(), admin.getStatus(),
                admin.isPasswordChangeNeeded(), admin.getLastLoginAt(), admin.getCreatedAt());
    }
}
