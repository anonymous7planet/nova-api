package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.entity.AdminAccountLimitEntity;
import com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException;
import com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException;
import com.nova.anonymousplanet.auth.repository.AdminAccountLimitRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminAccountLimitService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 권한별 인원 제한. 로그인할 수 있는 관리자만 센다 (탈퇴·사용 중지·아이디 없는 예전 관리자는 뺀다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAccountLimitService {

    private final AdminAccountLimitRepository adminAccountLimitRepository;
    private final UserRepository userRepository;

    /**
     * 그 권한에 자리가 있는지 확인한다. 없으면 409 (AUTH-409-08).
     * 제한 줄을 잠그고 세므로, 부른 쪽은 같은 트랜잭션에서 계정까지 저장해야 한다. 또 앞서 끝난 추가가 보이도록
     * READ_COMMITTED 트랜잭션에서 불러야 한다 (MySQL 기본값은 트랜잭션에서 처음 조회한 때의 인원수를 계속 보여 준다).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkSeat(UserRoleCode role) {
        Integer max = findForUpdate().maxOf(role);
        if (max != null && count(role) >= max) {
            throw new AdminAccountLimitException();
        }
    }

    /**
     * 로그인할 수 있는 최고관리자가 한 명뿐이면 409 (AUTH-409-04). 0명이 되면 관리자 계정을 관리할 사람이 없어진다.
     * 최고관리자를 줄이기 직전에 checkSeat 와 같은 조건으로 부른다 (서로를 동시에 내려도 한 명은 남는다).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkNotLastSuperAdmin() {
        lock();
        if (count(UserRoleCode.SYSTEM) <= 1) {
            throw new LastAdminWithdrawException();
        }
    }

    /** 관리자 계정을 바꾸는 일을 한 번에 하나씩 처리하게 한다. 계정을 읽기 전에 불러야 앞서 끝난 변경이 보인다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock() {
        findForUpdate();
    }

    @Transactional(readOnly = true)
    public AdminAccountDto.LimitResponse getLimit(UserInfo operator) {
        AdminPermissions.requireSuperAdmin(operator);
        return toResponse(adminAccountLimitRepository.findById(AdminAccountLimitEntity.ID).orElseThrow(AdminAccountLimitService::missingRow));
    }

    /** 제한을 통째로 바꾼다. 지금 인원보다 작게 줄여도 기존 관리자는 그대로이고 새로 늘리는 것만 막힌다 */
    @Transactional
    public AdminAccountDto.LimitResponse updateLimit(UserInfo operator, AdminAccountDto.LimitUpdateRequest request) {
        AdminPermissions.requireSuperAdmin(operator);
        AdminAccountLimitEntity limit = findForUpdate();
        AdminActivityContext.limitChange("최고관리자 최대 인원", limit.getMaxSystem(), request.maxSystem());
        AdminActivityContext.limitChange("관리자 최대 인원", limit.getMaxAdmin(), request.maxAdmin());
        AdminActivityContext.limitChange("매니저 최대 인원", limit.getMaxManager(), request.maxManager());
        AdminActivityContext.limitChange("분석가 최대 인원", limit.getMaxAnalyst(), request.maxAnalyst());
        limit.change(request.maxSystem(), request.maxAdmin(), request.maxManager(), request.maxAnalyst());
        log.info("관리자 인원 제한 변경 operatorUuid={}, system={}, admin={}, manager={}, analyst={}", operator.userUuid(),
                request.maxSystem(), request.maxAdmin(), request.maxManager(), request.maxAnalyst());
        return toResponse(limit);
    }

    private AdminAccountDto.LimitResponse toResponse(AdminAccountLimitEntity limit) {
        return new AdminAccountDto.LimitResponse(limit.getMaxSystem(), limit.getMaxAdmin(), limit.getMaxManager(), limit.getMaxAnalyst(),
                count(UserRoleCode.SYSTEM), count(UserRoleCode.ADMIN), count(UserRoleCode.MANAGER), count(UserRoleCode.ANALYST));
    }

    private long count(UserRoleCode role) {
        return userRepository.countByRoleAndStatusAndLoginIdIsNotNull(role, UserStatusCode.NORMAL);
    }

    private AdminAccountLimitEntity findForUpdate() {
        return adminAccountLimitRepository.findForUpdate().orElseThrow(AdminAccountLimitService::missingRow);
    }

    private static IllegalStateException missingRow() {
        return new IllegalStateException("tb_admin_account_limit 에 id = 1 줄이 없습니다. Flyway V9 가 만든 줄을 지우지 않았는지 확인하세요.");
    }
}
