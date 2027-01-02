package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.client.member.MemberInternalClient;
import com.nova.anonymousplanet.client.member.MemberInternalDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ActivityMemberSearchTest {

    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final MemberInternalClient members = mock(MemberInternalClient.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<MemberInternalClient> provider = mock(ObjectProvider.class);
    private final ActivityMemberSearch search = new ActivityMemberSearch(accounts, users, provider);

    private static AdminActivityDto.SearchQuery query(String nickname, String name) {
        return new AdminActivityDto.SearchQuery(null, null, null, null, null, nickname, name);
    }

    @BeforeEach
    void setUp() {
        when(provider.getObject()).thenReturn(members);
    }

    private void named(String name, Long userId, String uuid) {
        UserEntity user = mock(UserEntity.class);
        when(user.getUuid()).thenReturn(uuid);
        when(accounts.findIdsByName(name)).thenReturn(List.of(userId));
        when(users.findAllByIdIn(List.of(userId))).thenReturn(List.of(user));
    }

    @Test
    @DisplayName("조건이 없으면 거르지 않는다 (빈 글자도 조건이 아니다)")
    void noCondition() {
        assertThat(search.targets(query(null, " "))).isNull();
        verifyNoInteractions(accounts, users, members);
    }

    @Test
    @DisplayName("닉네임과 이름을 함께 주면 둘 다 맞는 회원만 남는다")
    void both() {
        named("홍길동", 7L, "uuid-7");
        when(members.findByNickname(new MemberInternalDto.NicknameRequest("별"))).thenReturn(new MemberInternalDto.UserUuids(List.of("uuid-7", "uuid-8")));

        assertThat(search.targets(query(null, "홍길동"))).containsExactly("uuid-7");
        assertThat(search.targets(query("별", null))).containsExactlyInAnyOrder("uuid-7", "uuid-8");
        assertThat(search.targets(query("별", "홍길동"))).containsExactly("uuid-7");
    }

    @Test
    @DisplayName("맞는 회원이 없으면 빈 목록이다 (전체가 나오지 않는다)")
    void nobody() {
        when(accounts.findIdsByName("없음")).thenReturn(List.of());

        assertThat(search.targets(query(null, "없음"))).isEmpty();
    }
}
