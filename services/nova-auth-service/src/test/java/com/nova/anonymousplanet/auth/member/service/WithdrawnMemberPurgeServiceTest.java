package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.configuration.properties.WithdrawalProperties;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.WithdrawnMemberRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : WithdrawnMemberPurgeServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 탈퇴 회원 개인정보 삭제 테스트. 실제 삭제는 AuthFlowIntegrationTest 가 확인한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class WithdrawnMemberPurgeServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 5, 0);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private final WithdrawnMemberRepository withdrawn = mock(WithdrawnMemberRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final UserProfileImageRepository images = mock(UserProfileImageRepository.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private UserEntity user;

    private WithdrawnMemberPurgeService service(Period purgeAfter) {
        return new WithdrawnMemberPurgeService(withdrawn, client(users), mock(UserProfileRepository.class), images, mock(UserHobbyRepository.class),
                mock(UserIntroductionRepository.class), storage, entityManager, new WithdrawalProperties(null, purgeAfter), CLOCK);
    }

    private final WithdrawnMemberPurgeService service = service(Period.ofMonths(6));

    @BeforeEach
    void setUp() {
        user = UserEntity.builder().id(1L).uuid("member").role(UserRoleCode.USER).status(UserStatusCode.NORMAL)
                .emailHash("email").phoneNumberHash("phone").ciHash("ci").password("encoded").build();
        when(users.findForUpdate(1L)).thenReturn(Optional.of(user));
        when(images.findByUserIdOrderBySortOrderAsc(1L)).thenReturn(List.of(UserProfileImageEntity.create(1L, "member/a.jpg", 1, false)));
        when(withdrawn.findRoomIds(1L)).thenReturn(List.of(5L));
        when(withdrawn.findChatImageKeys(List.of(5L))).thenReturn(List.of("chats/5/b.jpg"));
    }

    @Test
    @DisplayName("기간을 정하지 않으면 아무도 찾지 않는다")
    void disabled() {
        assertThat(service(null).findTargets(0L, 10)).isEmpty();
        verifyNoInteractions(withdrawn);
        user.withdraw(NOW.minusYears(3));
        assertThatThrownBy(() -> service(null).purge(1L)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("탈퇴하지 않았거나, 6개월이 막 되었거나, 관리자면 지우지 않는다")
    void guards() {
        assertThatThrownBy(() -> service.purge(1L)).isInstanceOf(IllegalStateException.class);
        user.withdraw(NOW.minusMonths(6));
        assertThatThrownBy(() -> service.purge(1L)).isInstanceOf(IllegalStateException.class);
        user.withdraw(NOW.minusYears(1));
        user.changeRole(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.purge(1L)).isInstanceOf(IllegalStateException.class);
        assertThat(user.getPurgedAt()).isNull();
        verifyNoInteractions(storage);
    }

    @Test
    @DisplayName("기간이 지나면 비밀번호와 사진·채팅 파일을 지우고, 제재가 없으면 재가입을 막던 해시도 지운다")
    void purge() {
        user.withdraw(NOW.minusMonths(6).minusSeconds(1));
        service.purge(1L);
        assertThat(user.getPurgedAt()).isEqualTo(NOW);
        assertThat(user.getPassword()).isNull();
        assertThat(user.isIdentityReleased()).isTrue();
        assertThat(user.getCiHash()).isNull();
        verify(storage).delete("member/a.jpg");
        verify(storage).delete("chats/5/b.jpg");
        verify(withdrawn).deleteMemos(1L);
        verify(withdrawn).deleteSurveyAnswers(1L);
    }

    @Test
    @DisplayName("유효한 제재가 있으면 해시를 남겼다가, 제재가 끝나면 해시만 지운다")
    void keepsHashWhileSanctioned() {
        user.withdraw(NOW.minusYears(1));
        when(withdrawn.hasActiveSanction(anyLong(), any(), any())).thenReturn(true, false);
        service.purge(1L);
        assertThat(user.getEmailHash()).isEqualTo("email");
        assertThat(user.getCiHash()).isEqualTo("ci");
        service.purge(1L);
        assertThat(user.isIdentityReleased()).isTrue();
        verify(withdrawn).deleteRooms(any()); // 이미 지운 것은 다시 지우지 않는다
    }

    @Test
    @DisplayName("DB 저장이 실패하면 파일을 지우지 않는다")
    void keepsFilesOnFailure() {
        user.withdraw(NOW.minusYears(1));
        doThrow(new IllegalStateException("DB")).when(entityManager).flush();
        assertThatThrownBy(() -> service.purge(1L)).hasMessage("DB");
        verifyNoInteractions(storage);
    }

    @Test
    @DisplayName("프로필은 성별·서비스·모드와 계정 기록만 남는다. 칸을 새로 추가하고 지우는 것을 잊으면 실패한다")
    void purgeProfile() throws Exception {
        UserProfileEntity profile = BeanUtils.instantiateClass(UserProfileEntity.class.getDeclaredConstructor());
        Set<String> kept = Set.of("id", "serviceMode", "friendEnabled", "datingEnabled", "gender",
                "userUuid", "accountStatus", "lastLoginAt", "joinedAt", "withdrawnAt", "reportCount"); // 계정 표에도 남는 기록
        for (Field field : UserProfileEntity.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && !kept.contains(field.getName())) {
                Class<?> type = field.getType();
                Object value = type.isEnum() ? type.getEnumConstants()[0] : type == String.class ? "값" : type == Integer.class ? (Object) 1
                        : type == Double.class ? (Object) 1.5 : type == java.math.BigDecimal.class ? (Object) java.math.BigDecimal.TEN : type == LocalDateTime.class ? (Object) NOW : NOW.toLocalDate();
                ReflectionTestUtils.setField(profile, field.getName(), value);
            }
        }
        profile.purge();
        for (Field field : UserProfileEntity.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && !kept.contains(field.getName())) {
                assertThat(ReflectionTestUtils.getField(profile, field.getName())).as(field.getName()).isNull();
            }
        }
    }

    @Test
    @DisplayName("매일 작업: 한 회원이 실패해도 나머지를 처리하고, 실패한 회원을 끝없이 되풀이하지 않는다")
    void cleaner() {
        WithdrawnMemberPurgeService purges = mock(WithdrawnMemberPurgeService.class);
        when(purges.findTargets(0L, WithdrawnMemberCleaner.BATCH)).thenReturn(List.of(1L, 2L));
        when(purges.findTargets(2L, WithdrawnMemberCleaner.BATCH)).thenReturn(List.of(3L));
        when(purges.findTargets(3L, WithdrawnMemberCleaner.BATCH)).thenReturn(List.of());
        doThrow(new IllegalStateException("실패")).when(purges).purge(1L);
        new WithdrawnMemberCleaner(purges).purgeExpired();
        verify(purges).purge(1L);
        verify(purges).purge(2L);
        verify(purges).purge(3L);
    }

    private LocalAccountInternalClient client(UserRepository users) {
        MemberAccountService accounts = new MemberAccountService(users, null, null, null, null, entityManager);
        return new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK);
    }
}
