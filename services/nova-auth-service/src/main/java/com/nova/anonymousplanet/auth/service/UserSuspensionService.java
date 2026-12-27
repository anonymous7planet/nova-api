package com.nova.anonymousplanet.auth.service;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserSuspensionService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 일반 회원 이용 정지·해제. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다. 관리자 계정은 AdminAccountService 가 맡는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserSuspensionService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** 정지: 로그인을 막고 모든 기기를 바로 로그아웃한다. 이미 정지 중이면 사유와 일시를 새로 적는다 */
    @Transactional
    public void suspend(UserInfo operator, String userUuid, String reason) {
        UserEntity user = findMember(operator, userUuid);
        if (user.getStatus() == UserStatusCode.PENDING) { // 정지를 풀면 정상이 되므로, 승인을 건너뛰게 된다
            throw new ConflictException(AuthErrorCode.SIGNUP_WAITING_SUSPEND);
        }
        AdminActivityContext.change("상태", user.getStatus().getDesc(), UserStatusCode.SUSPENDED.getDesc());
        user.suspend(reason.trim(), LocalDateTime.now(clock));
        publishStatus(user);
        tokenService.logoutAll(user.getUuid());
        log.info("회원 이용 정지 userUuid={}, operatorUuid={}", user.getUuid(), operator.userUuid());
    }

    /** 해제: 비밀번호는 쓰던 그대로다. 정지 중이 아니면 아무것도 바꾸지 않는다 */
    @Transactional
    public void resume(UserInfo operator, String userUuid) {
        UserEntity user = findMember(operator, userUuid);
        if (user.getStatus() != UserStatusCode.SUSPENDED) {
            return;
        }
        AdminActivityContext.change("상태", user.getStatus().getDesc(), UserStatusCode.NORMAL.getDesc());
        user.resume();
        publishStatus(user);
        log.info("회원 이용 정지 해제 userUuid={}, operatorUuid={}", user.getUuid(), operator.userUuid());
    }

    /** 기간이 끝난 정지를 매시간 푼다. 그 전에 로그인하면 로그인할 때 바로 풀린다 */
    @Scheduled(cron = "0 10 * * * *")
    @Transactional
    public void releaseExpired() {
        List<UserEntity> expired = userRepository.findExpiredSuspensions(UserStatusCode.SUSPENDED, LocalDateTime.now(clock));
        expired.forEach(user -> {
            user.resume();
            publishStatus(user);
        });
        if (!expired.isEmpty()) {
            log.info("기간이 끝난 이용 정지 해제 count={}", expired.size());
        }
    }

    private void publishStatus(UserEntity user) {
        eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), user.getWithdrawnAt()));
    }

    /** 없거나 탈퇴한 회원, 관리자 계정은 404 */
    private UserEntity findMember(UserInfo operator, String userUuid) {
        AdminPermissions.requireAdmin(operator);
        return userRepository.findByUuid(userUuid)
                .filter(user -> user.getRole() == UserRoleCode.USER && user.getStatus() != UserStatusCode.WITHDRAWN)
                .orElseThrow(UserNotFoundException::new);
    }
}
