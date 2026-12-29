package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.LocalAccountInternalClient;
import org.springframework.test.util.ReflectionTestUtils;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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
    private final UserRepository users = mock(UserRepository.class);
    private final EncryptionProvider encryptionProvider = mock(EncryptionProvider.class);
    private final AdminMemberService service = new AdminMemberService(
            profileRepository, hobbyRepository, introductionRepository, imageRepository,
            new LocalAccountInternalClient(new MemberAccountService(users, null, null, encryptionProvider, null, null), new InternalAccountService(new MemberAccountService(users, null, null, encryptionProvider, null, null)), java.time.Clock.systemUTC()), encryptionProvider, java.time.Clock.systemUTC());

    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);

    private UserEntity user;
    private final UserProfileEntity profile = mock(UserProfileEntity.class);

    @BeforeEach
    void setUp() {
        user = UserEntity.createUser("member", "e", "p", null, "encoded", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        user.approveRegistration();
        user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand("enc:user@example.com", "enc:01012345678", null, "enc:홍길동", "enc:서울", "hash", "enc:강남구"));
        ReflectionTestUtils.setField(user, "id", 1L);
        when(profile.getId()).thenReturn(1L);
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(users.findAllByIdIn(any())).thenReturn(List.of(user));
        when(users.findIdsByContactHash(any(), any())).thenReturn(List.of(1L));
        when(profile.getAccountStatus()).thenAnswer(call -> user.getStatus());
        when(profile.getWithdrawnAt()).thenAnswer(call -> user.getWithdrawnAt());
        when(profile.getNickname()).thenReturn("별빛");
        when(profile.getGender()).thenReturn(GenderCode.MALE);
        when(encryptionProvider.decrypt(anyString())).thenAnswer(call -> {
            String value = call.getArgument(0);
            if (!value.startsWith("enc:")) {
                throw new IllegalStateException("암호문이 아님");
            }
            return value.substring(4);
        });
        when(profileRepository.findByUserUuid("member")).thenReturn(Optional.of(profile));
    }

    @Test
    @DisplayName("목록: 이름을 가리고, 최근 가입 순으로 요청한 페이지를 돌려준다")
    void list() {
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        when(profileRepository.findAll(any(Specification.class), pageable.capture()))
                .thenAnswer(call -> new PageImpl<>(List.of(profile), call.getArgument(1), 41));

        NovaPagingResponse<AdminMemberDto.MemberSummary> result =
                service.getMembers(ADMIN, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 2, 20));

        assertThat(result.totalElements()).isEqualTo(41);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.content()).singleElement().satisfies(member -> {
            assertThat(member.name()).isEqualTo("홍*동");
            assertThat(member.nickname()).isEqualTo("별빛");
            assertThat(member.status()).isEqualTo(UserStatusCode.NORMAL);
        });
        assertThat(pageable.getValue().getSort().getOrderFor("id").isDescending()).isTrue();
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
        service.getMembers(operator, new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, 0, 20));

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
    @DisplayName("이메일·휴대폰 찾기: 저장할 때와 같은 모양의 해시로 찾는다 (휴대폰은 - 와 공백을 뺀다)")
    void findByContact() {
        when(profileRepository.findAll(any(Specification.class), any(org.springframework.data.domain.Sort.class))).thenReturn(List.of(profile));

        assertThat(service.findByContact(" 010-1234 5678 ")).hasSize(1);
        assertThat(service.findByContact("a-b@example.com")).hasSize(1);

        verify(encryptionProvider).hashForSearch("01012345678");
        verify(encryptionProvider).hashForSearch("a-b@example.com");
    }

    @Test
    @DisplayName("상세: 이름·이메일·휴대폰을 가리고 정지 사유, 관심사, 사진을 함께 돌려준다")
    void detail() {
        user.suspend("욕설 신고", LocalDateTime.of(2026, 12, 24, 9, 0));
        when(hobbyRepository.findByUserIdOrderByIdAsc(any())).thenReturn(List.of(UserHobbyEntity.create(1L, HobbyCode.TRAVEL)));
        when(imageRepository.findByUserIdOrderBySortOrderAsc(any())).thenReturn(List.of(UserProfileImageEntity.create(1L, "member/a.jpg", 1, false)));

        AdminMemberDto.MemberDetail detail = service.getMember("member");

        assertThat(detail.info().account().name()).isEqualTo("홍*동");
        assertThat(detail.info().account().email()).isEqualTo("us****@example.com");
        assertThat(detail.info().account().phoneNumber()).isEqualTo("010-****-5678");
        assertThat(detail.info().account().city()).isEqualTo("서울");
        assertThat(detail.suspendedReason()).isEqualTo("욕설 신고");
        assertThat(detail.info().hobbies()).containsExactly(HobbyCode.TRAVEL);
        assertThat(detail.images()).singleElement().satisfies(image ->
                assertThat(image.url()).isEqualTo("/api/auth/v1/members/member/profile-images/a.jpg"));
    }

    @Test
    @DisplayName("상세: 재가입으로 이메일·휴대폰을 비운 탈퇴 계정도 오류 없이 null 로 보여 준다")
    void releasedDetail() {
        user.withdraw(LocalDateTime.of(2026, 12, 24, 9, 0));
        user.releaseIdentity();

        AdminMemberDto.MemberDetail detail = service.getMember("member");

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
        user.purge(purgedAt);

        AdminMemberDto.MemberDetail detail = service.getMember("member");

        assertThat(detail.purgedAt()).isEqualTo(purgedAt);
        assertThat(detail.summary().name()).isNull();
        assertThat(detail.info().account().email()).isNull();
        assertThat(detail.info().account().phoneNumber()).isNull();
        assertThat(detail.info().account().city()).isNull();
    }

    @Test
    @DisplayName("상세: 없는 회원은 404")
    void notFound() {
        assertThatThrownBy(() -> service.getMember("nobody")).isInstanceOf(UserNotFoundException.class);
    }

    @ParameterizedTest(name = "{0}: memberType={1}, serviceMode={2}")
    @CsvSource({"MANAGER, MATCH, ", "MANAGER, , MATCH", "ANALYST, MATCH, "})
    @DisplayName("맞선 회원만 찾는 것은 관리자 이상만 할 수 있다")
    void matchMembersNeedAdmin(UserRoleCode role, com.nova.anonymousplanet.auth.member.constant.MemberTypeCode type,
                               com.nova.anonymousplanet.sample.constant.ServiceModeCode mode) {
        AdminMemberDto.SearchRequest request = new AdminMemberDto.SearchRequest(null, null, null, mode, type, null, null, null, null, null, null, null, null, null, null, null, null);
        when(profileRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        assertThatThrownBy(() -> service.getMembers(operator(role), request)).isInstanceOf(com.nova.anonymousplanet.core.exception.category.ForbiddenException.class);
        assertThat(service.getMembers(ADMIN, request).content()).isEmpty();
    }
}
