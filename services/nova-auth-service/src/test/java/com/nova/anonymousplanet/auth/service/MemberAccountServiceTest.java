package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : MemberAccountServiceTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 회원 쪽이 계정을 다루는 통로
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberAccountServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 27, 13, 0);

    private final UserRepository users = mock(UserRepository.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final MemberAccountService service = new MemberAccountService(mock(LoginHistoryService.class), mock(UserStatusHistoryService.class), users, mock(com.nova.anonymousplanet.auth.repository.UserPrivacyRepository.class), mock(UserAuthService.class), mock(TokenService.class), encryption, events, entityManager);
    private UserEntity user;

    @BeforeEach
    void setUp() {
        user = UserEntity.builder().id(1L).uuid("member").role(UserRoleCode.USER).status(UserStatusCode.NORMAL)
                .emailHash("email").phoneNumberHash("phone").ciHash("ci").password("encoded").build();
        user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand("enc:user@example.com", "enc:01012345678", null, "enc:홍길동", "hash-name", "enc:서울", "hash", "enc:강남구"));
        when(users.findForUpdate(1L)).thenReturn(Optional.of(user));
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
    }

    @Test
    @DisplayName("정지와 해제는 회원을 잠그고 바꾼 뒤, 프로필 사본을 맞추도록 새 상태를 알린다")
    void status() {
        service.suspend(1L, "욕설", NOW, NOW.plusDays(15));
        assertThat(service.lock(1L)).isEqualTo(new MemberAccountDto.State(1L, "member", UserRoleCode.USER, UserStatusCode.SUSPENDED, NOW, NOW.plusDays(15), null, null));
        verify(events).publishEvent(new AccountEvent.StatusChanged(1L, UserStatusCode.SUSPENDED, null));

        service.suspend(1L, "영구 정지", NOW, null);
        assertThat(service.lock(1L).suspendedUntil()).as("기간이 없는 정지").isNull();

        service.resume(1L);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        verify(events).publishEvent(new AccountEvent.StatusChanged(1L, UserStatusCode.NORMAL, null));
    }

    @Test
    @DisplayName("없는 계정이면 404 이고 아무것도 알리지 않는다")
    void unknown() {
        assertThatThrownBy(() -> service.lock(2L)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.suspend(2L, "욕설", NOW, null)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.getDetail(2L)).isInstanceOf(UserNotFoundException.class);
        assertThat(service.lockByUuid("none")).isEmpty();
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("신고 횟수는 계정을 먼저 올리고 사본을 올리도록 알린다")
    void reportCount() {
        service.increaseReportCount(1L);
        var order = inOrder(users, events);
        order.verify(users).increaseReportCount(1L);
        order.verify(events).publishEvent(new AccountEvent.Reported(1L));
    }

    @Test
    @DisplayName("로그인 아이디: null 번호는 무시하고, 찾을 번호가 없으면 조회하지 않는다")
    void loginIds() {
        assertThat(service.getLoginIds(Arrays.asList(null, null))).isEmpty();
        assertThat(service.getLoginId(null)).isNull();
        verify(users, never()).findLoginIds(any());

        when(users.findLoginIds(Set.of(9L))).thenReturn(List.of(new UserRepository.LoginId(9L, "manager01")));
        assertThat(service.getLoginIds(Arrays.asList(9L, null, 9L))).isEqualTo(Map.of(9L, "manager01"));
        assertThat(service.getLoginId(9L)).isEqualTo("manager01");
        assertThat(service.getLoginId(8L)).as("아이디가 없는 계정").isNull();
    }

    @Test
    @DisplayName("가린 이름: 개인정보를 지운 회원은 들어 있지 않고, 번호가 없으면 조회하지 않는다")
    void maskedNames() {
        UserEntity purged = UserEntity.builder().id(2L).uuid("purged").build();
        when(users.findAllByIdIn(List.of(1L, 2L))).thenReturn(List.of(user, purged));
        assertThat(service.getMaskedNames(List.of(1L, 2L))).isEqualTo(Map.of(1L, "홍*동"));
        assertThat(service.getMaskedNames(List.of())).isEmpty();
        verify(users, never()).findAllByIdIn(List.of());
    }

    @Test
    @DisplayName("개인정보 삭제: 비밀번호와 개인정보 줄을 지우고 재가입을 막는 해시는 남긴다. 해시는 따로 지운다")
    void purge() {
        var privacy = user.getPrivacy();
        service.purge(1L, NOW);
        verify(entityManager).remove(privacy);
        assertThat(user.getPassword()).isNull();
        assertThat(user.getPurgedAt()).isEqualTo(NOW);
        assertThat(user.getEmailHash()).isEqualTo("email");

        service.releaseIdentity(1L);
        assertThat(user.isIdentityReleased()).isTrue();
        assertThat(user.getCiHash()).isNull();
    }

    @Test
    @DisplayName("새 계정의 주소는 로그에 남지 않는다")
    void createdHidesAddress() {
        assertThat(MemberAccountDto.Created.from(user).toString()).isEqualTo("Created[userId=1]");
        assertThat(MemberAccountDto.Created.from(user).city()).isEqualTo("enc:서울");
    }
}
