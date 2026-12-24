package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.activity.ActivityChange;
import com.nova.anonymousplanet.auth.activity.ActivityCsv;
import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.entity.AdminActivityLogEntity;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.ActivityExportTooLargeException;
import com.nova.anonymousplanet.auth.repository.AdminActivityLogRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminActivityService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 저장과 조회. 조회는 최고관리자(SYSTEM)만 할 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class AdminActivityService {

    /** 한 번에 내려받는 최대 건수 */
    static final int EXPORT_MAX = 10_000;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    private final AdminActivityLogRepository adminActivityLogRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    /**
     * 끝난 요청 하나.
     *
     * @param user      게이트웨이가 인증한 사용자 (로그인·로그아웃은 null 일 수 있다)
     * @param loginId   관리자 로그인에 입력한 아이디
     * @param ownerUuid refresh 토큰으로 확인한 계정 (로그아웃)
     */
    public record Activity(UserInfo user, String loginId, String ownerUuid, String action, String actionName, String target, String reason, List<ActivityChange> changes,
                           String method, String path, int status, String errorCode, String ipAddress) {
    }

    /** 관리자의 요청만 남긴다. 일반 회원과 누구인지 알 수 없는 요청은 남기지 않는다 */
    public void record(Activity activity) {
        String loginId = activity.loginId();
        String uuid = null;
        UserRoleCode role = null;
        if (loginId != null) { // 로그인 시도: 없는 아이디여도 남긴다
            UserEntity admin = userRepository.findByLoginId(loginId).orElse(null);
            uuid = admin != null ? admin.getUuid() : null;
            role = admin != null ? admin.getRole() : null;
        } else {
            uuid = activity.user() != null ? activity.user().userUuid() : activity.ownerUuid();
            if (uuid == null || (activity.user() != null && !UserAuthService.ADMIN_ROLES.contains(activity.user().userRole()))) {
                return;
            }
            UserEntity admin = userRepository.findByUuid(uuid).orElse(null);
            loginId = admin != null ? admin.getLoginId() : null;
            role = activity.user() != null ? activity.user().userRole() : admin != null ? admin.getRole() : null;
            if (!UserAuthService.ADMIN_ROLES.contains(role)) {
                return;
            }
        }
        adminActivityLogRepository.save(AdminActivityLogEntity.builder()
                .occurredAt(LocalDateTime.now(clock))
                .adminUuid(uuid)
                .adminLoginId(loginId)
                .adminRole(role)
                .action(activity.action())
                .actionName(activity.actionName())
                .target(activity.target())
                .reason(activity.reason())
                .changes(activity.status() < 400 ? activity.changes() : List.of()) // 실패하면 바뀐 것이 없다
                .httpMethod(activity.method())
                .path(activity.path())
                .httpStatus(activity.status())
                .errorCode(activity.errorCode())
                .ipAddress(activity.ipAddress())
                .build());
    }

    /** 활동 기록 조회 (최신 순) */
    public NovaPagingResponse<AdminActivityDto.ActivityResponse> getActivities(UserInfo operator, AdminActivityDto.SearchQuery query, int page, int size) {
        AdminPermissions.requireSuperAdmin(operator);
        return NovaPagingUtils.from(
                adminActivityLogRepository.findAll(AdminActivityLogRepository.matches(query), PageRequest.of(page, size, NEWEST_FIRST)),
                AdminActivityDto.ActivityResponse::from);
    }

    /** 활동 기록 CSV. 조용히 잘린 파일을 주지 않도록 최대 건수를 넘으면 400 (AUTH-400-11) */
    public byte[] exportCsv(UserInfo operator, AdminActivityDto.SearchQuery query) {
        AdminPermissions.requireSuperAdmin(operator);
        Page<AdminActivityLogEntity> found = adminActivityLogRepository.findAll(AdminActivityLogRepository.matches(query),
                PageRequest.of(0, EXPORT_MAX, NEWEST_FIRST));
        if (found.getTotalElements() > EXPORT_MAX) {
            throw new ActivityExportTooLargeException();
        }
        return ActivityCsv.write(found.map(AdminActivityDto.ActivityResponse::from).getContent());
    }
}
