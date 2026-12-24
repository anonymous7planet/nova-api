package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminSessionDto;
import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminSessionService
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 관리자용 회원 세션 관리 (로그인 기기 조회, 강제 로그아웃)
 *
 * - 권한 검사는 공통 NovaAdminAccessInterceptor(/v1/admin/**)가 처리한다.
 * - 세션을 지우면 gateway 세션 확인에서 즉시 401이 되므로 access 토큰도 바로 막힌다.
 * - 강제 로그아웃만으로는 재로그인을 막지 못한다. 계정을 막으려면 회원 상태를 정지로 바꾸고 세션을 삭제해야 한다.
 * - 강제 로그아웃은 누가·누구를·왜 했는지 로그로 남긴다. (추후 필요 시 이력 테이블로 이전)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminSessionService {

    private final JwtRefreshTokenStore tokenStore;
    private final UserRepository userRepository;

    /**
     * 회원의 로그인된 기기 목록 (최근 사용 순)
     */
    public List<AdminSessionDto.SessionResponse> getSessions(UserInfo operator, String userUuid) {
        checkTarget(operator, userUuid);
        return tokenStore.getAll(new RefreshTokenStoreDto.GetRequest(userUuid, null)).stream()
                .sorted(Comparator.comparing(
                        (RefreshTokenStoreDto.GetResponse session) -> session.issuedAt() != null ? session.issuedAt() : 0L)
                        .reversed())
                .map(AdminSessionDto.SessionResponse::from)
                .toList();
    }

    /**
     * 회원의 모든 기기 강제 로그아웃
     */
    public void forceLogoutAll(UserInfo operator, String userUuid, String reason) {
        checkTarget(operator, userUuid);
        tokenStore.deleteAll(new RefreshTokenStoreDto.DeleteRequest(userUuid, null));
        log.info("[관리자 강제 로그아웃] 전체 기기 admin={}, target={}, reason={}", operator.userUuid(), userUuid, reason);
    }

    /**
     * 회원의 특정 기기 강제 로그아웃
     */
    public void forceLogoutDevice(UserInfo operator, String userUuid, String deviceId, String reason) {
        checkTarget(operator, userUuid);
        tokenStore.delete(new RefreshTokenStoreDto.DeleteRequest(userUuid, deviceId));
        log.info("[관리자 강제 로그아웃] 기기 admin={}, target={}, deviceId={}, reason={}", operator.userUuid(), userUuid, deviceId, reason);
    }

    /** 관리자 계정의 세션은 최고관리자만 다룬다. 아래 권한이 위 권한을 로그아웃시키지 못하게 한다 */
    private void checkTarget(UserInfo operator, String userUuid) {
        if (userRepository.findByUuid(userUuid).filter(user -> user.getRole() != UserRoleCode.USER).isPresent()) {
            AdminPermissions.requireSuperAdmin(operator);
        }
    }
}
