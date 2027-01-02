package com.nova.anonymousplanet.member.service;

import java.util.List;
import java.util.ArrayList;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.member.constant.RejectTypeCode;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.support.FakeAccountClient;
import com.nova.anonymousplanet.member.support.FakeAccount;
import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.security.context.UserInfo;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SignupApprovalServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인·반려 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SignupApprovalServiceTest {

    private final FakeAccountClient accounts = new FakeAccountClient(java.time.Clock.systemUTC());
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
    private static final UserInfo MANAGER = operator(UserRoleCode.MANAGER);

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final List<MemberApplicationEntity> saved = new ArrayList<>();
    private final MemberApplicationRepository applications = mock(MemberApplicationRepository.class);
    private final ApplicationItems items = new ApplicationItems(mock(com.nova.anonymousplanet.member.repository.UserProfileImageRepository.class),
            mock(com.nova.anonymousplanet.member.repository.UserHobbyRepository.class), mock(com.nova.anonymousplanet.member.repository.UserIntroductionRepository.class),
            mock(com.nova.anonymousplanet.member.repository.MemberApplicationRepository.class), mock(com.nova.anonymousplanet.member.storage.FileStorage.class));
    private final SignupApprovalService service = new SignupApprovalService(accounts, profiles,
            new ServiceModeService(new ServiceModeProperties(24, 31), profiles, mock(DatingItemService.class), CLOCK), notifications, CLOCK, applications, items, new ReviewerAssigner(accounts, applications, CLOCK));
    private FakeAccount user;
    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        when(applications.save(any())).thenAnswer(call -> {
            saved.add(call.getArgument(0));
            return call.getArgument(0);
        });
        when(applications.findFirstByUserIdAndStageOrderByIdDesc(any(), any())).thenAnswer(call -> saved.isEmpty() ? Optional.empty() : Optional.of(saved.getLast()));
        user = accounts.add(new FakeAccount(1L, "member"));
        user.waitForApproval();
        profile = UserProfileEntity.create(new com.nova.anonymousplanet.client.account.AccountInternalDto.ProfileSource(1L, "member", UserStatusCode.PENDING, null, null, "enc-city", "hash", "enc-district", null, null), mock(MemberCommand.UserProfileCommand.class));
        profile.waitForApproval();
        when(profiles.findById(any())).thenReturn(Optional.of(profile));
        when(profiles.findForUpdate(any())).thenReturn(Optional.of(profile));
        when(profiles.findByUserUuidForUpdate("member")).thenReturn(Optional.of(profile));
    }

    @Test
    @DisplayName("승인하면 정상 회원·친구 모드가 되고 모든 기기에서 로그아웃된다")
    void approve() {
        assertThat(service.getMyApproval(1L).approval()).isEqualTo(SignupApprovalCode.WAITING);

        service.approve(MANAGER, "member");

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(profile.getServiceMode().getCode()).isEqualTo("DATE");
        assertThat(service.getMyApproval(1L).approval()).isEqualTo(SignupApprovalCode.APPROVED);
        assertThat(accounts.loggedOut).contains("member");
    }

    @Test
    @DisplayName("반려하면 사유가 남고 대기 상태는 그대로다. 다시 신청하면 사유가 지워진다")
    void rejectAndReapply() {
        service.reject(MANAGER, "member", retry("  사진을 바꿔 주세요 "));

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.PENDING);
        assertThat(service.getMyApproval(1L)).satisfies(my -> {
            assertThat(my.approval()).isEqualTo(SignupApprovalCode.REJECTED);
            assertThat(my.rejectedReason()).isEqualTo("사진을 바꿔 주세요");
            assertThat(my.rejectedAt()).isEqualTo(NOW);
        });
        assertThat(accounts.loggedOut).isEmpty();

        assertThat(service.reapply(1L)).satisfies(my -> {
            assertThat(my.approval()).isEqualTo(SignupApprovalCode.WAITING);
            assertThat(my.rejectedReason()).isNull();
            assertThat(my.rejectedAt()).isNull();
        });
    }

    @Test
    @DisplayName("반려한 회원도 승인할 수 있고, 승인하면 반려 사유를 지운다")
    void approveRejected() {
        service.reject(MANAGER, "member", retry("사유"));
        service.approve(MANAGER, "member");

        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(profile.getRejectedReason()).isNull();
        assertThat(profile.getRejectedAt()).isNull();
    }

    @Test
    @DisplayName("승인된 회원은 다시 승인·반려할 수 없고(409), 다시 신청해도 바뀌지 않는다")
    void notWaiting() {
        service.approve(MANAGER, "member");

        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOfSatisfying(ConflictException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.SIGNUP_NOT_WAITING));
        assertThatThrownBy(() -> service.reject(MANAGER, "member", retry("사유"))).isInstanceOf(ConflictException.class);
        assertThat(service.reapply(1L).approval()).isEqualTo(SignupApprovalCode.APPROVED);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = "USER", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("관리자 계정, 없거나 탈퇴한 회원은 404")
    void notFound(UserRoleCode role) {
        FakeAccount admin = accounts.add(new FakeAccount(2L, "admin"));
        admin.changeRole(UserRoleCode.ADMIN);
        assertThatThrownBy(() -> service.approve(MANAGER, "admin")).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.approve(MANAGER, "none")).isInstanceOf(UserNotFoundException.class);

        user.withdraw(NOW);
        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOf(UserNotFoundException.class);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.WITHDRAWN);
    }

    private static SignupApprovalDto.RejectRequest retry(String reason) {
        return new SignupApprovalDto.RejectRequest(reason, null, null, null);
    }

    @Test
    @DisplayName("매니저의 영구 반려는 관리자에게 올라가 회원에게는 심사 중이고, 관리자가 결정하면 적용된다")
    void escalateAndDecide() {
        UserInfo admin = operator(UserRoleCode.ADMIN);
        assertThatThrownBy(() -> service.reject(MANAGER, "member", new SignupApprovalDto.RejectRequest("도용", RejectTypeCode.PERMANENT, " ", null)))
                .isInstanceOf(BadRequestException.class);

        service.reject(MANAGER, "member", new SignupApprovalDto.RejectRequest("도용", RejectTypeCode.PERMANENT, "확인해 주세요", null));
        assertThat(service.getMyApproval(1L).approval()).isEqualTo(SignupApprovalCode.WAITING);
        assertThatThrownBy(() -> service.approve(MANAGER, "member")).isInstanceOf(ForbiddenException.class);

        service.decide(admin, "member", new SignupApprovalDto.DecisionRequest(SignupApprovalDto.Decision.UPHOLD, null, null));
        assertThat(service.getMyApproval(1L)).satisfies(my -> {
            assertThat(my.approval()).isEqualTo(SignupApprovalCode.REJECTED);
            assertThat(my.rejectType()).isEqualTo(RejectTypeCode.PERMANENT);
        });
        assertThatThrownBy(() -> service.reapply(1L)).isInstanceOf(ConflictException.class);
        assertThat(accounts.signupBlocked).containsExactly(1L);

        service.appeal(1L, "본인 사진입니다");
        assertThatThrownBy(() -> service.decideAppeal(admin, "member", true)).isInstanceOf(ConflictException.class);
        service.decideAppeal(operator(UserRoleCode.SYSTEM), "member", true);
        assertThat(accounts.signupBlocked).isEmpty();
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @Test
    @DisplayName("처음 결정한 최고관리자는 다른 관리자가 있으면 이의를 처리할 수 없고, 없으면 처리한다")
    void appealBySameSuperAdmin() {
        UserInfo root = operator(UserRoleCode.SYSTEM);
        service.reject(root, "member", new SignupApprovalDto.RejectRequest("도용", RejectTypeCode.PERMANENT, null, null));
        service.appeal(1L, "본인 사진입니다");
        accounts.reviewers.add(reviewer(2000L, "other", UserRoleCode.ADMIN));
        assertThatThrownBy(() -> service.decideAppeal(root, "member", true)).isInstanceOf(ConflictException.class);

        accounts.reviewers.clear();
        accounts.reviewers.add(reviewer(2001L, "clerk", UserRoleCode.MANAGER)); // 매니저는 이의를 볼 수 없어 세지 않는다
        service.decideAppeal(root, "member", true);
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @Test
    @DisplayName("다시 신청하면 심사 상세에 지난번 반려 때와 달라진 항목을 보여 주고, 결과를 메일로도 부탁한다")
    void changedItemsAndMail() {
        when(applications.findByUserIdAndStageOrderByIdDesc(any(), any())).thenAnswer(call -> saved.reversed());
        assertThat(service.review(MANAGER, "member").changedItems()).as("처음 신청").isNull();

        service.reject(MANAGER, "member", retry("사유"));
        service.reapply(1L);
        assertThat(service.review(MANAGER, "member").changedItems()).isEmpty();
        org.springframework.test.util.ReflectionTestUtils.setField(profile, "nickname", "새닉네임");
        assertThat(service.review(MANAGER, "member").changedItems()).containsExactly("NICKNAME");

        service.approve(MANAGER, "member");
        assertThat(accounts.reviewMails).containsExactly("1:false:사유", "1:true:null");
    }

    @Test
    @DisplayName("심사 상세에 같은 본인인증의 과거 계정과 그 신청 기록을 보여 준다")
    void pastAccounts() {
        accounts.pastAccounts.put(1L, List.of(new com.nova.anonymousplanet.client.account.AccountInternalDto.PastAccount(
                77L, java.time.LocalDateTime.of(2026, 1, 1, 0, 0), java.time.LocalDateTime.of(2026, 2, 1, 0, 0))));

        var past = service.review(MANAGER, "member").pastAccounts();

        assertThat(past).singleElement().satisfies(account -> assertThat(account.withdrawnAt()).isNotNull());
        org.mockito.Mockito.verify(applications).findByUserIdOrderByIdDesc(77L);
    }

    @Test
    @DisplayName("담당자는 최고관리자를 뺀 심사자 중에서 정하고, 담당자와 최고관리자만 처리한다")
    void onlyAssigneeOrSuperAdmin() {
        accounts.reviewers.add(reviewer(1000L, "root", UserRoleCode.SYSTEM));
        UserInfo other = new UserInfo(8L, "other", UserRoleCode.ADMIN, UserStatusCode.NORMAL, "127.0.0.1");

        assertThatThrownBy(() -> service.approve(other, "member")).isInstanceOfSatisfying(ForbiddenException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.APPLICATION_NOT_ASSIGNED));
        assertThat(saved.getLast().getAssigneeId()).isEqualTo(9L);
        service.approve(operator(UserRoleCode.SYSTEM), "member");
        assertThat(user.getStatus()).isEqualTo(UserStatusCode.NORMAL);
    }

    @Test
    @DisplayName("담당자는 최고관리자만 바꾸고, 바꾼 담당자가 처리한다")
    void changeAssignee() {
        accounts.reviewers.add(reviewer(8L, "next", UserRoleCode.ADMIN));
        service.reject(operator(UserRoleCode.SYSTEM), "member", retry("사유"));
        service.reapply(1L);
        UserInfo root = operator(UserRoleCode.SYSTEM);

        assertThatThrownBy(() -> service.changeAssignee(operator(UserRoleCode.ADMIN), "member", "next")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeAssignee(root, "member", "none")).isInstanceOf(BadRequestException.class);
        service.changeAssignee(root, "member", "next");
        assertThat(saved.getLast().getAssigneeId()).isEqualTo(8L);
    }

    @Test
    @DisplayName("담당자가 심사할 수 없게 되면 처리 전 신청을 다시 배정하고, 뽑을 사람이 없으면 비운다")
    void reassign() {
        service.getMyApproval(1L);
        service.approve(operator(UserRoleCode.SYSTEM), "member"); // 신청을 만든다
        MemberApplicationEntity open = MemberApplicationEntity.apply(1L, saved.getLast().getStage(), null, NOW.toLocalDate());
        open.assign(9L, NOW);
        when(applications.findByStatusIn(any())).thenReturn(List.of(open));
        ReviewerAssigner assigner = new ReviewerAssigner(accounts, applications, CLOCK);

        assigner.reassign();
        assertThat(open.getAssigneeId()).isEqualTo(9L);

        accounts.reviewers.clear();
        accounts.reviewers.add(reviewer(8L, "next", UserRoleCode.MANAGER));
        assigner.reassign();
        assertThat(open.getAssigneeId()).isEqualTo(8L);

        accounts.reviewers.clear();
        assigner.reassign();
        assertThat(open.getAssigneeId()).isNull();
    }

    private static com.nova.anonymousplanet.client.account.AccountInternalDto.Reviewer reviewer(Long id, String loginId, UserRoleCode role) {
        return new com.nova.anonymousplanet.client.account.AccountInternalDto.Reviewer(id, loginId, "이름", role);
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(9L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }
}
