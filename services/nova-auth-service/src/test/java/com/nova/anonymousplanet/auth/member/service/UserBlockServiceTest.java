package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserBlockRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserBlockServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class UserBlockServiceTest {

    private final UserBlockRepository blocks = mock(UserBlockRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final FriendService friends = mock(FriendService.class);
    private final UserBlockService service = new UserBlockService(blocks, profiles, users, friends);

    @BeforeEach
    void setUp() {
        UserProfileEntity me = mock(UserProfileEntity.class);
        when(me.getId()).thenReturn(1L);
        when(profiles.findAllForUpdate(List.of(1L, 2L))).thenReturn(List.of(me));
        user(1L, "me", UserRoleCode.USER);
        user(2L, "target", UserRoleCode.USER);
        user(3L, "admin", UserRoleCode.ADMIN);
    }

    private void user(Long id, String uuid, UserRoleCode role) {
        when(users.findByUuid(uuid)).thenReturn(Optional.of(UserEntity.builder().id(id).uuid(uuid).role(role).build()));
    }

    @Test
    @DisplayName("차단하고, 이미 차단했으면 다시 저장하지 않으며, 해제하면 지운다")
    void block() {
        service.block(1L, "target");
        verify(friends).separate(1L, 2L);
        when(blocks.existsByUserIdAndTargetUserId(1L, 2L)).thenReturn(true);
        service.block(1L, "target");
        verify(blocks).save(any());
        service.unblock(1L, "target");
        verify(blocks).deleteByUserIdAndTargetUserId(1L, 2L);
    }

    @Test
    @DisplayName("본인은 400, 관리자나 없는 회원은 404")
    void invalid() {
        assertThatThrownBy(() -> service.block(1L, "me")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.block(9L, "target")).as("프로필이 없는 계정").isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.block(1L, "admin")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.block(1L, "none")).isInstanceOf(UserNotFoundException.class);
        verify(blocks, never()).save(any());
    }
}
