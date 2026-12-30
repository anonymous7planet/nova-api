package com.nova.anonymousplanet.member.support;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import java.time.LocalDateTime;

/** 테스트용 계정. auth 의 계정에서 회원 코드가 내부 API 로 볼 수 있는 값만 가진다 */
public class FakeAccount {

    private final Long id;
    private final String uuid;
    private UserRoleCode role = UserRoleCode.USER;
    private UserStatusCode status = UserStatusCode.NORMAL;
    private String suspendedReason;
    private LocalDateTime suspendedAt;
    private LocalDateTime suspendedUntil;
    private LocalDateTime withdrawnAt;
    private LocalDateTime purgedAt;
    private boolean identityReleased;

    public FakeAccount(Long id, String uuid) {
        this.id = id;
        this.uuid = uuid;
    }

    public void suspend(String reason, LocalDateTime now) {
        suspendUntil(reason, now, null);
    }

    public void suspendUntil(String reason, LocalDateTime now, LocalDateTime until) {
        status = UserStatusCode.SUSPENDED;
        suspendedReason = reason;
        suspendedAt = now;
        suspendedUntil = until;
    }

    public void resume() {
        status = UserStatusCode.NORMAL;
        suspendedReason = null;
        suspendedAt = null;
        suspendedUntil = null;
    }

    public void waitForApproval() {
        status = UserStatusCode.PENDING;
    }

    public void approveRegistration() {
        status = UserStatusCode.NORMAL;
    }

    public void withdraw(LocalDateTime now) {
        status = UserStatusCode.WITHDRAWN;
        withdrawnAt = now;
    }

    public void changeRole(UserRoleCode role) {
        this.role = role;
    }

    public void purge(LocalDateTime now) {
        purgedAt = now;
    }

    public void releaseIdentity() {
        identityReleased = true;
    }

    public Long getId() {
        return id;
    }

    public String getUuid() {
        return uuid;
    }

    public UserRoleCode getRole() {
        return role;
    }

    public UserStatusCode getStatus() {
        return status;
    }

    public String getSuspendedReason() {
        return suspendedReason;
    }

    public LocalDateTime getSuspendedAt() {
        return suspendedAt;
    }

    public LocalDateTime getSuspendedUntil() {
        return suspendedUntil;
    }

    public LocalDateTime getWithdrawnAt() {
        return withdrawnAt;
    }

    public LocalDateTime getPurgedAt() {
        return purgedAt;
    }

    public boolean isIdentityReleased() {
        return identityReleased;
    }
}
