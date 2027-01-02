package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminMemberModeServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 관리자의 모드 끝내기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMemberModeServiceTest {

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final AdminMemberModeService service = new AdminMemberModeService(profiles, notifications, Clock.systemUTC());

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(9L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    private UserProfileEntity dating() {
        UserProfileEntity profile = BeanUtils.instantiateClass(UserProfileEntity.class);
        ReflectionTestUtils.setField(profile, "id", 1L);
        profile.approveDating(java.time.LocalDateTime.now());
        when(profiles.findByUserUuidForUpdate("member")).thenReturn(Optional.of(profile));
        return profile;
    }

    @Test
    @DisplayName("소개팅/맞선을 끝내면 승인을 거두고 친구찾기를 켜고 알린다")
    void endDating() {
        UserProfileEntity profile = dating();

        service.end(operator(UserRoleCode.ADMIN), "member", MemberModeCode.DATING);

        assertThat(profile.isDatingEnabled()).isFalse();
        assertThat(profile.isFriendEnabled()).isTrue();
        assertThat(profile.canUseDating(java.time.LocalDateTime.now())).isFalse();
        verify(notifications).notify(1L, NotificationTypeCode.MODE_ENDED, null, null, null);
    }

    @Test
    @DisplayName("매니저는 403이고, 남은 모드가 없게 되면 400")
    void notAllowed() {
        UserProfileEntity profile = dating();
        assertThatThrownBy(() -> service.end(operator(UserRoleCode.MANAGER), "member", MemberModeCode.DATING)).isInstanceOf(ForbiddenException.class);

        service.end(operator(UserRoleCode.ADMIN), "member", MemberModeCode.DATING);

        assertThatThrownBy(() -> service.end(operator(UserRoleCode.ADMIN), "member", MemberModeCode.FRIEND)).isInstanceOf(BadRequestException.class);
        assertThat(profile.isFriendEnabled()).isTrue();
    }
}
