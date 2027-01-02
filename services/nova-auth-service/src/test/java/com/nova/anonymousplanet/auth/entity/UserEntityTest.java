package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UserEntity.updateLastLogin: 계정 단위 마지막 로그인 일시 (1시간 이내 재로그인은 갱신 생략)
 */
class UserEntityTest {

    @Test
    @DisplayName("마지막 로그인 기록이 없으면 지금 시각으로 저장한다")
    void firstLogin() {
        UserEntity user = UserEntity.builder().build();

        LocalDateTime before = LocalDateTime.now();
        user.updateLastLogin();

        assertNotNull(user.getLastLoginAt());
        assertFalse(user.getLastLoginAt().isBefore(before));
    }

    @Test
    @DisplayName("마지막 로그인이 1시간 이내면 DB 쓰기를 줄이기 위해 갱신하지 않는다")
    void withinOneHourSkips() {
        LocalDateTime recent = LocalDateTime.now().minusMinutes(30);
        UserEntity user = UserEntity.builder().lastLoginAt(recent).build();

        user.updateLastLogin();

        assertEquals(recent, user.getLastLoginAt());
    }

    @Test
    @DisplayName("마지막 로그인이 1시간보다 오래됐으면 지금 시각으로 갱신한다")
    void olderThanOneHourUpdates() {
        LocalDateTime old = LocalDateTime.now().minusHours(2);
        UserEntity user = UserEntity.builder().lastLoginAt(old).build();

        user.updateLastLogin();

        assertTrue(user.getLastLoginAt().isAfter(old.plusHours(1)));
    }

    @Test
    @DisplayName("관리자 계정은 본인인증 없이(CI 없음) LOCAL로 만든다")
    void adminHasNoCi() {
        UserEntity admin = UserEntity.createAdminUser("uuid", "planet01", "encoded", UserRoleCode.ADMIN);

        assertEquals("planet01", admin.getLoginId());
        assertEquals("admin:uuid", admin.getEmailHash());
        assertEquals("admin:uuid", admin.getPhoneNumberHash());
        assertNull(admin.getCiHash());
        assertEquals(LoginProviderCode.LOCAL, admin.getLoginProvider());
        assertEquals(UserStatusCode.NORMAL, admin.getStatus());
    }

    @Test
    @DisplayName("소셜 계정은 제공자가 준 CI를 저장한다 (없으면 비워 둔다)")
    void socialKeepsCi() {
        assertEquals("ci", social("ci").getCiHash());
        assertNull(social(null).getCiHash());
    }

    private static UserEntity social(String ciHash) {
        return UserEntity.createSocialUser("uuid", "email", "phone", ciHash, LoginProviderCode.KAKAO, UserRoleCode.USER, YesNoCode.YES);
    }

    @Test
    @DisplayName("가입 승인은 계정 상태만 바꾼다")
    void approve() {
        UserEntity user = social(null);

        user.approveRegistration();

        assertEquals(UserStatusCode.NORMAL, user.getStatus());
        assertEquals(YesNoCode.YES, user.getIsActive());
    }

    @Test
    @DisplayName("일반 가입 계정은 승인 절차 없이 바로 정상(NORMAL)·활성이라 로그인할 수 있다")
    void createUserIsNormal() {
        UserEntity user = UserEntity.createUser("uuid", "email-hash", "phone-hash", null, "encoded",
                LoginProviderCode.LOCAL, UserRoleCode.USER, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);

        assertEquals(UserStatusCode.NORMAL, user.getStatus());
        assertEquals(YesNoCode.YES, user.getIsActive());
        assertTrue(user.getStatus().isLoginAllowed());
    }
    @Test
    @DisplayName("탈퇴하면 상태·활성 여부·탈퇴 일시만 바뀌고 나머지는 남는다")
    void withdraw() {
        UserEntity user = UserEntity.createUser("uuid", "email-hash", "phone-hash", "ci-hash", "encoded",
                LoginProviderCode.LOCAL, UserRoleCode.USER, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        LocalDateTime at = LocalDateTime.of(2026, 12, 22, 9, 0);

        user.withdraw(at);

        assertEquals(UserStatusCode.WITHDRAWN, user.getStatus());
        assertEquals(YesNoCode.NO, user.getIsActive());
        assertEquals(at, user.getWithdrawnAt());
        assertFalse(user.getStatus().isLoginAllowed());
        assertEquals("email-hash", user.getEmailHash());
    }

    @Test
    @DisplayName("정보 해제(재가입 허용 시)는 이메일·휴대폰 해시를 released:{uuid} 로 바꾸고 CI는 비운다 (칸 길이 100자 안)")
    void releaseIdentity() {
        UserEntity user = UserEntity.createUser("11111111-2222-3333-4444-555555555555", "email-hash", "phone-hash", "ci-hash", "encoded",
                LoginProviderCode.LOCAL, UserRoleCode.USER, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);

        user.releaseIdentity();

        assertEquals("released:11111111-2222-3333-4444-555555555555", user.getEmailHash());
        assertEquals(user.getEmailHash(), user.getPhoneNumberHash());
        assertNull(user.getCiHash());
        assertEquals("ci-hash", user.getReleasedCiHash());
        assertTrue(user.getEmailHash().length() <= 100);
    }

    @Test
    @DisplayName("개인정보를 지우면 생년월일도 지우고, 통계에 쓰는 성별은 남긴다")
    void purgeRemovesBirthDate() {
        UserEntity user = UserEntity.createUser("uuid", "email-hash", "phone-hash", "ci-hash", "encoded",
                LoginProviderCode.LOCAL, UserRoleCode.USER, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.registerIdentity(LocalDate.of(1990, 5, 5), GenderCode.FEMALE);
        user.withdraw(LocalDateTime.of(2026, 1, 1, 0, 0));

        user.purge(LocalDateTime.of(2026, 8, 1, 0, 0));

        assertNull(user.getBirthDate());
        assertEquals(GenderCode.FEMALE, user.getGender());
    }
}
