package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberMemoDto;
import com.nova.anonymousplanet.auth.member.entity.MemberMemoEntity;
import com.nova.anonymousplanet.auth.member.repository.MemberMemoRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberMemoServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 운영 메모 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberMemoServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.now(CLOCK);
    private static final UserInfo WRITER = operator(9L, UserRoleCode.MANAGER);

    private final MemberMemoRepository memos = mock(MemberMemoRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final MemberMemoService service = new MemberMemoService(memos, profiles, new LocalAccountInternalClient(accounts, new InternalAccountService(accounts), CLOCK), encryption, CLOCK);
    private final MemberMemoEntity memo = MemberMemoEntity.create(1L, "enc:안내함", 9L, NOW);

    @BeforeEach
    void setUp() {
        when(encryption.encrypt(anyString())).thenAnswer(call -> "enc:" + call.<String>getArgument(0));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
        when(memos.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 7L);
            return call.getArgument(0);
        });
        ReflectionTestUtils.setField(memo, "id", 7L);
        when(memos.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(memo));
        when(accounts.getLoginId(9L)).thenReturn("manager01");
        when(accounts.getLoginIds(List.of(9L))).thenReturn(java.util.Map.of(9L, "manager01"));
        member(false);
    }

    private void member(boolean purged) {
        UserProfileEntity member = mock(UserProfileEntity.class);
        when(member.getId()).thenReturn(1L);
        when(member.isPurged()).thenReturn(purged);
        when(profiles.findIdByUserUuid("member")).thenReturn(Optional.of(1L));
        when(profiles.findByUserUuidForUpdate("member")).thenReturn(Optional.of(member));
    }

    private static UserInfo operator(Long id, UserRoleCode role) {
        return new UserInfo(id, "operator-" + id, role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("쓰기: 내용을 암호화해 저장하고, 쓴 관리자의 아이디와 일시를 돌려준다")
    void create() {
        assertThat(service.create(WRITER, "member", "사진 교체 안내함"))
                .isEqualTo(new MemberMemoDto.MemoResponse(7L, "사진 교체 안내함", "manager01", NOW, true));
        verify(encryption).encrypt("사진 교체 안내함");
    }

    @Test
    @DisplayName("쓰기: 99개일 때는 되고, 100개면 409")
    void limit() {
        when(memos.countByUserId(1L)).thenReturn(99L);
        assertThat(service.create(WRITER, "member", "메모").memoId()).isEqualTo(7L);

        when(memos.countByUserId(1L)).thenReturn(100L);
        assertCode(() -> service.create(WRITER, "member", "메모"), AuthErrorCode.MEMBER_MEMO_LIMIT_EXCEEDED);
    }

    @Test
    @DisplayName("쓰기: 탈퇴한 회원에게는 쓸 수 있고, 개인정보를 지운 뒤에는 409")
    void withdrawnMember() {
        assertThat(service.create(WRITER, "member", "메모").memoId()).isEqualTo(7L);

        member(true);
        assertCode(() -> service.create(WRITER, "member", "메모"), AuthErrorCode.MEMBER_MEMO_PURGED);
    }

    @Test
    @DisplayName("없는 회원과 관리자 계정은 조회·쓰기·삭제 모두 404")
    void notMember() {
        assertThatThrownBy(() -> service.getMemos(WRITER, "nobody", 0, 20)).isInstanceOf(UserNotFoundException.class); // 관리자 계정도 프로필이 없다
        assertThatThrownBy(() -> service.create(WRITER, "nobody", "메모")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.delete(WRITER, "nobody", 7L)).isInstanceOf(UserNotFoundException.class);
        verify(memos, never()).save(any());
        verify(memos, never()).delete(any());
    }

    @Test
    @DisplayName("목록: 쓴 사람과 최고관리자에게만 deletable 이 true 다")
    void deletable() {
        PageRequest page = PageRequest.of(0, 20);
        when(memos.findByUserIdOrderByIdDesc(1L, page)).thenReturn(new PageImpl<>(List.of(memo), page, 1));
        assertThat(service.getMemos(WRITER, "member", 0, 20).content().getFirst().writtenBy()).isEqualTo("manager01");

        assertThat(deletable(WRITER)).isTrue();
        assertThat(deletable(operator(1L, UserRoleCode.SYSTEM))).isTrue();
        assertThat(deletable(operator(8L, UserRoleCode.MANAGER))).isFalse();
        assertThat(deletable(operator(8L, UserRoleCode.ADMIN))).isFalse();
    }

    private boolean deletable(UserInfo operator) {
        return service.getMemos(operator, "member", 0, 20).content().getFirst().deletable();
    }

    @Test
    @DisplayName("삭제: 쓴 사람과 최고관리자만 할 수 있고, 다른 관리자는 403")
    void delete() {
        assertCode(() -> service.delete(operator(8L, UserRoleCode.MANAGER), "member", 7L), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.delete(operator(8L, UserRoleCode.ADMIN), "member", 7L), CommonErrorCode.AUTH_FORBIDDEN);
        verify(memos, never()).delete(any());

        service.delete(WRITER, "member", 7L);
        service.delete(operator(1L, UserRoleCode.SYSTEM), "member", 7L);
        verify(memos, org.mockito.Mockito.times(2)).delete(memo);
    }

    @Test
    @DisplayName("삭제: 이 회원의 메모가 아니거나 없으면 404")
    void deleteUnknown() {
        assertCode(() -> service.delete(WRITER, "member", 8L), AuthErrorCode.MEMBER_MEMO_NOT_FOUND);
    }
}
