package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.support.FakeAccountClient;
import com.nova.anonymousplanet.member.support.FakeAccount;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminMemberServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 목록·검색·상세 단위 테스트. 실제 검색 조건은 AuthFlowIntegrationTest 가 확인한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMemberServiceTest {

    private final UserProfileRepository profileRepository = mock(UserProfileRepository.class);
    private final UserHobbyRepository hobbyRepository = mock(UserHobbyRepository.class);
    private final UserIntroductionRepository introductionRepository = mock(UserIntroductionRepository.class);
    private final UserProfileImageRepository imageRepository = mock(UserProfileImageRepository.class);
    private final FakeAccountClient accounts = new FakeAccountClient(java.time.Clock.systemUTC());
    private final AdminMemberService service = new AdminMemberService(
            profileRepository, hobbyRepository, mock(com.nova.anonymousplanet.member.repository.UserSpecialtyRepository.class), introductionRepository, imageRepository,
            accounts, mock(EncryptionProvider.class), java.time.Clock.systemUTC(), mock(DatingItemService.class), mock(com.nova.anonymousplanet.member.repository.FriendRequestRepository.class));

    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);

    private FakeAccount user;
    private final UserProfileEntity profile = mock(UserProfileEntity.class);

    @BeforeEach
    void setUp() {
        user = accounts.add(new FakeAccount(1L, "member"));
        accounts.maskedNames.put(1L, "홍*동");
        accounts.details.put(1L, detail("us****@example.com", "010-****-5678", "서울", null, null));
        when(profile.getId()).thenReturn(1L);
        when(profile.getAccountStatus()).thenAnswer(call -> user.getStatus());
        when(profile.getWithdrawnAt()).thenAnswer(call -> user.getWithdrawnAt());
        when(profile.getNickname()).thenReturn("별빛");
        when(profile.getGender()).thenReturn(GenderCode.MALE);
        when(profileRepository.findByUserUuid("member")).thenReturn(Optional.of(profile));
    }

    /** 가리기는 auth 가 하므로 가린 값을 그대로 넣는다 */
    private static AccountInternalDto.Detail detail(String email, String phone, String city, String reason, LocalDateTime purgedAt) {
        return new AccountInternalDto.Detail(new AccountInternalDto.Account("member", email, purgedAt == null ? "홍*동" : null, phone, city, "강남구",
                LoginProviderCode.LOCAL, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO), reason, null, null, purgedAt);
    }

    @Test
    @DisplayName("목록: 이름을 가리고, 최근 가입 순으로 요청한 페이지를 돌려준다")
    void list() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(profileRepository.findAll(any(Specification.class), pageable.capture()))
                .thenAnswer(call -> new PageImpl<>(List.of(profile), call.getArgument(1), 41));

        NovaPagingResponse<AdminMemberDto.MemberSummary> result =
                service.getMembers(ADMIN, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 2, 20, null));

        assertThat(result.totalElements()).isEqualTo(41);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.content()).singleElement().satisfies(member -> {
            assertThat(member.name()).isEqualTo("홍*동");
            assertThat(member.nickname()).isEqualTo("별빛");
            assertThat(member.status()).isEqualTo(UserStatusCode.NORMAL);
        });
        assertThat(pageable.getValue().getSort().getOrderFor("id").isDescending()).isTrue();
    }

    @Test
    @DisplayName("목록: 소개팅을 켠 회원이 7일 이상 접속하지 않으면 소개 상태가 INACTIVE 다")
    void inactiveIntroductionState() {
        UserProfileEntity idle = org.springframework.beans.BeanUtils.instantiateClass(UserProfileEntity.class);
        org.springframework.test.util.ReflectionTestUtils.setField(idle, "id", 5L);
        idle.approveDating(java.time.LocalDateTime.now());
        org.springframework.test.util.ReflectionTestUtils.setField(idle, "datingEnabled", com.nova.anonymousplanet.core.constant.YesNoCode.YES);
        org.springframework.test.util.ReflectionTestUtils.setField(idle, "accountStatus", UserStatusCode.NORMAL);
        org.springframework.test.util.ReflectionTestUtils.setField(idle, "lastAccessAt", java.time.LocalDateTime.now().minusDays(8));
        when(profileRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(idle)));

        NovaPagingResponse<AdminMemberDto.MemberSummary> result =
                service.getMembers(ADMIN, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 20, null));

        assertThat(result.content()).singleElement()
                .satisfies(member -> assertThat(member.introductionState()).isEqualTo(AdminMemberDto.IntroductionState.INACTIVE));
    }

    @ParameterizedTest(name = "{0} → 빼기 {1}")
    @CsvSource({"SYSTEM, false", "ADMIN, false", "MANAGER, true"})
    @DisplayName("목록: 개인정보를 지운 탈퇴 회원은 매니저에게만 빠진다")
    void purgedMembersAreHiddenFromManager(UserRoleCode role, boolean hidden) {
        assertThat(excludesPurged(operator(role))).isEqualTo(hidden);
    }

    @Test
    @DisplayName("목록: 누구인지 모르면 개인정보를 지운 탈퇴 회원을 뺀다")
    void purgedMembersAreHiddenFromUnknownOperator() {
        assertThat(excludesPurged(null)).isTrue();
    }

    /** 목록 조건에 "사는 곳이 있는 회원" 이 들어갔는지 */
    @SuppressWarnings("unchecked")
    private boolean excludesPurged(UserInfo operator) {
        ArgumentCaptor<Specification<UserProfileEntity>> condition = ArgumentCaptor.forClass(Specification.class);
        when(profileRepository.findAll(condition.capture(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        service.getMembers(operator, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 20, null));

        Root<UserProfileEntity> root = mock(Root.class);
        Path<Object> city = mock(Path.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class);
        when(root.get("city")).thenReturn(city);
        condition.getValue().toPredicate(root, mock(CriteriaQuery.class), cb);
        return mockingDetails(cb).getInvocations().stream()
                .anyMatch(call -> call.getMethod().getName().equals("isNotNull") && call.getArgument(0) == city);
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("이메일·휴대폰 찾기: auth 에서 받은 번호의 프로필을 돌려준다")
    void findByContact() {
        accounts.contacts.put("a-b@example.com", List.of(1L));
        when(profileRepository.findAll(any(Specification.class), any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(profile));

        assertThat(service.findByContact("a-b@example.com")).hasSize(1);
    }

    @Test
    @DisplayName("상세: 이름·이메일·휴대폰을 가리고 정지 사유, 관심사, 사진을 함께 돌려준다")
    void detail() {
        accounts.details.put(1L, detail("us****@example.com", "010-****-5678", "서울", "욕설 신고", null));
        when(hobbyRepository.findByUserIdOrderByIdAsc(any())).thenReturn(List.of(UserHobbyEntity.create(1L, HobbyCode.TRAVEL)));
        when(imageRepository.findByUserIdOrderBySortOrderAsc(any())).thenReturn(List.of(UserProfileImageEntity.create(1L, "member/a.jpg", 1, false)));

        AdminMemberDto.MemberDetail detail = service.getMember(new com.nova.anonymousplanet.security.context.UserInfo(1L, "op", com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL, "127.0.0.1"), "member");

        assertThat(detail.info().account().name()).isEqualTo("홍*동");
        assertThat(detail.info().account().email()).isEqualTo("us****@example.com");
        assertThat(detail.info().account().phoneNumber()).isEqualTo("010-****-5678");
        assertThat(detail.info().account().city()).isEqualTo("서울");
        assertThat(detail.suspendedReason()).isEqualTo("욕설 신고");
        assertThat(detail.info().hobbies()).containsExactly(HobbyCode.TRAVEL);
        assertThat(detail.images()).singleElement().satisfies(image ->
                assertThat(image.url()).isEqualTo("/api/member/v1/members/member/profile-images/a.jpg"));
    }

    @Test
    @DisplayName("상세: 재가입으로 이메일·휴대폰을 비운 탈퇴 계정도 오류 없이 null 로 보여 준다")
    void releasedDetail() {
        user.withdraw(LocalDateTime.of(2026, 12, 24, 9, 0));
        accounts.details.put(1L, detail(null, null, "서울", null, null));

        AdminMemberDto.MemberDetail detail = service.getMember(new com.nova.anonymousplanet.security.context.UserInfo(1L, "op", com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL, "127.0.0.1"), "member");

        assertThat(detail.info().account().email()).isNull();
        assertThat(detail.info().account().phoneNumber()).isNull();
        assertThat(detail.info().account().name()).isEqualTo("홍*동");
        assertThat(detail.withdrawnAt()).isNotNull();
    }

    @Test
    @DisplayName("상세: 개인정보를 모두 지운 탈퇴 계정도 오류 없이 보여 주고, 지운 일시를 알려 준다")
    void purgedDetail() {
        LocalDateTime purgedAt = LocalDateTime.of(2027, 6, 25, 4, 50);
        user.withdraw(LocalDateTime.of(2026, 12, 24, 9, 0));
        accounts.maskedNames.clear();
        accounts.details.put(1L, detail(null, null, null, null, purgedAt));

        AdminMemberDto.MemberDetail detail = service.getMember(new com.nova.anonymousplanet.security.context.UserInfo(1L, "op", com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL, "127.0.0.1"), "member");

        assertThat(detail.purgedAt()).isEqualTo(purgedAt);
        assertThat(detail.summary().name()).isNull();
        assertThat(detail.info().account().email()).isNull();
        assertThat(detail.info().account().phoneNumber()).isNull();
        assertThat(detail.info().account().city()).isNull();
    }

    @Test
    @DisplayName("상세: 없는 회원은 404")
    void notFound() {
        assertThatThrownBy(() -> service.getMember(new com.nova.anonymousplanet.security.context.UserInfo(1L, "op", com.nova.anonymousplanet.core.constant.UserRoleCode.ADMIN, com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL, "127.0.0.1"), "nobody")).isInstanceOf(UserNotFoundException.class);
    }

    @ParameterizedTest(name = "{0}: memberType={1}, serviceMode={2}")
    @CsvSource({"MANAGER, MATCH, ", "MANAGER, , MATCH", "ANALYST, MATCH, "})
    @DisplayName("맞선 회원만 찾는 것은 관리자 이상만 할 수 있다")
    void matchMembersNeedAdmin(UserRoleCode role, com.nova.anonymousplanet.member.constant.MemberTypeCode type,
                               com.nova.anonymousplanet.sample.constant.ServiceModeCode mode) {
        AdminMemberDto.SearchRequest request = new AdminMemberDto.SearchRequest(null, null, null, mode, type, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        when(profileRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThatThrownBy(() -> service.getMembers(operator(role), request)).isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
        assertThat(service.getMembers(ADMIN, request).content()).isEmpty();
    }
}
