package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import org.springframework.data.domain.PageImpl;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.region.Regions;
import com.nova.anonymousplanet.member.repository.UserSpecialtyRepository;
import com.nova.anonymousplanet.member.entity.UserSpecialtyEntity;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import java.time.LocalDateTime;
import com.nova.anonymousplanet.member.dto.v1.AccountDto;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import lombok.extern.slf4j.Slf4j;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import java.util.Map;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.MemberSortCode;
import com.nova.anonymousplanet.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.MemberSpecifications;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminMemberService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 목록·검색·상세. 정지·해제는 공통 계정 기능(UserSuspensionService)이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

    private static final Sort NEWEST_FIRST = MemberSortCode.JOINED.getSort();
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final UserProfileRepository userProfileRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserSpecialtyRepository userSpecialtyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final UserProfileImageRepository userProfileImageRepository;
    private final AccountInternalClient accountClient;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;
    private final DatingItemService datingItemService;
    private final FriendRequestRepository friendRequestRepository;

    private static final LocalDateTime EPOCH = LocalDateTime.of(2000, 1, 1, 0, 0);

    /** 회원 목록. 정렬을 정하지 않으면 최근 가입 순. 맞선 회원과, 탈퇴 뒤 개인정보를 지운 회원은 관리자 이상에게만 보인다 */
    public NovaPagingResponse<AdminMemberDto.MemberSummary> getMembers(UserInfo operator, AdminMemberDto.SearchRequest request) {
        if (request.isMatchOnly()) {
            AdminPermissions.requireAdmin(operator);
        }
        AdminMemberDto.SearchQuery query = request.toQuery(LocalDate.now(clock.withZone(DAY_ZONE)), encryptionProvider.hashForSearch(Regions.city(request.city())));
        Specification<UserProfileEntity> condition = MemberSpecifications.matches(query);
        if (operator == null || !operator.isAdminOrAbove()) {
            condition = condition.and(MemberSpecifications.notPurged()).and(MemberSpecifications.notMatchMember());
        }
        if (request.name() != null && !request.name().isBlank()) {
            List<Long> named = accountClient.findByName(new AccountInternalDto.NameRequest(request.name())).userIds();
            condition = condition.and(named.isEmpty() ? (profile, criteria, cb) -> cb.disjunction() : MemberSpecifications.hasIdIn(named));
        }
        var profiles = userProfileRepository.findAll(condition, PageRequest.of(request.page(), request.size(), request.sort().getSort()));
        Map<Long, String> names = maskedNames(profiles.getContent());
        return NovaPagingUtils.from(profiles, profile -> toSummary(profile, names));
    }

    /** 이메일 또는 휴대폰 번호가 정확히 같은 회원. 일부만으로는 찾을 수 없다 */
    public List<AdminMemberDto.MemberSummary> findByContact(String contact) {
        List<Long> userIds = accountClient.findByContact(new AccountInternalDto.ContactRequest(contact)).userIds();
        if (userIds.isEmpty()) {
            return List.of();
        }
        List<UserProfileEntity> profiles = userProfileRepository.findAll(MemberSpecifications.hasIdIn(userIds), NEWEST_FIRST);
        Map<Long, String> names = maskedNames(profiles);
        return profiles.stream().map(profile -> toSummary(profile, names)).toList();
    }

    /** 회원 상세. 없는 회원과 관리자 계정은 404 */
    public AdminMemberDto.MemberDetail getMember(UserInfo operator, String userUuid) {
        UserProfileEntity profile = findForDetail(operator, userUuid);
        Long userId = profile.getId();
        AccountInternalDto.Detail account = accountClient.getDetail(userId);
        return new AdminMemberDto.MemberDetail(
                toSummary(profile, account.account().name()), account.suspendedReason(), account.suspendedAt(), account.suspendedUntil(), profile.getWithdrawnAt(), account.purgedAt(),
                profile.getRejectedReason(), profile.getRejectedAt(),
                MemberProfileDto.MyInfoResponse.of(
                        AccountDto.AccountResponse.from(account.account()),
                        profile,
                        userHobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserHobbyEntity::getHobby).toList(),
                        userIntroductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                                .map(i -> new MemberProfileDto.IntroductionRequest(i.getTitle(), i.getContent()))
                                .toList(),
                        userSpecialtyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserSpecialtyEntity::getSpecialty).toList()),
                userProfileImageRepository.findByUserIdOrderBySortOrderAsc(userId).stream()
                        .map(ProfileImageDto.ImageResponse::from)
                        .toList());
    }

    /** 상태 이력 (최신 순). 상세를 볼 수 있는 사람만 */
    public List<AdminMemberDto.StatusChangeResponse> getStatusHistory(UserInfo operator, String userUuid) {
        Long userId = findForDetail(operator, userUuid).getId();
        return accountClient.getStatusHistory(userId).changes().stream()
                .map(c -> new AdminMemberDto.StatusChangeResponse(c.changedAt(), c.from(), c.to(), c.reason(), c.actorLoginId()))
                .toList();
    }

    /** 가리지 않은 이름. 상세를 볼 수 있는 사람만 */
    public AdminMemberDto.NameResponse revealName(UserInfo operator, String userUuid) {
        Long userId = findForDetail(operator, userUuid).getId();
        return new AdminMemberDto.NameResponse(accountClient.getName(userId).names().get(userId));
    }

    /** 접속한 날짜 (최근 날짜부터). 상세를 볼 수 있는 사람만 */
    public NovaPagingResponse<AdminMemberDto.AccessDayResponse> getAccessDays(UserInfo operator, String userUuid, int page, int size) {
        Long userId = findForDetail(operator, userUuid).getId();
        AccountInternalDto.AccessDays days = accountClient.getAccessDays(userId, page, size);
        return NovaPagingUtils.from(new PageImpl<>(days.days(), PageRequest.of(page, size), days.totalDays()),
                d -> new AdminMemberDto.AccessDayResponse(d.date(), d.count(), d.lastAt()));
    }

    /** 하루의 접속 기록. IP 는 관리자 이상에게만 */
    public List<AdminMemberDto.AccessLogResponse> getAccessLogs(UserInfo operator, String userUuid, LocalDate date) {
        Long userId = findForDetail(operator, userUuid).getId();
        return accountClient.getAccessLogs(userId, date).logs().stream()
                .map(l -> new AdminMemberDto.AccessLogResponse(l.loggedAt(), l.deviceId(), l.deviceType(), l.appVersion(),
                        operator.isAdminOrAbove() ? l.ipAddress() : null))
                .toList();
    }

    /** 상세를 볼 회원. 맞선 회원은 관리자 이상만 */
    UserProfileEntity findForDetail(UserInfo operator, String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuid(userUuid)
                .orElseThrow(UserNotFoundException::new);
        if (profile.getUsedServiceMode() == ServiceModeCode.MATCH) {
            AdminPermissions.requireAdmin(operator);
        }
        return profile;
    }

    /** 정지: 로그인을 막고 모든 기기를 바로 로그아웃한다. 이미 정지 중이면 사유와 일시를 새로 적는다 */
    @Transactional
    public void suspend(UserInfo operator, String userUuid, String reason) {
        AccountInternalDto.State member = findAccount(operator, userUuid);
        if (member.status() == UserStatusCode.PENDING) { // 정지를 풀면 정상이 되므로, 승인을 건너뛰게 된다
            throw new ConflictException(MemberErrorCode.SIGNUP_WAITING_SUSPEND);
        }
        AdminActivityContext.change("상태", member.status().getDesc(), UserStatusCode.SUSPENDED.getDesc());
        accountClient.suspend(member.userId(), new AccountInternalDto.SuspendRequest(reason.trim(), LocalDateTime.now(clock), null));
        log.info("회원 이용 정지 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    /** 해제: 비밀번호는 쓰던 그대로다. 정지 중이 아니면 아무것도 바꾸지 않는다 */
    @Transactional
    public void resume(UserInfo operator, String userUuid) {
        AccountInternalDto.State member = findAccount(operator, userUuid);
        if (member.status() != UserStatusCode.SUSPENDED) {
            return;
        }
        AdminActivityContext.change("상태", member.status().getDesc(), UserStatusCode.NORMAL.getDesc());
        accountClient.resume(member.userId());
        log.info("회원 이용 정지 해제 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }

    /** 없거나 탈퇴한 회원, 관리자 계정은 404 */
    private AccountInternalDto.State findAccount(UserInfo operator, String userUuid) {
        AdminPermissions.requireAdmin(operator);
        AccountInternalDto.State member = accountClient.getStateByUuid(userUuid);
        if (member.role() != UserRoleCode.USER || member.status() == UserStatusCode.WITHDRAWN) {
            throw new UserNotFoundException();
        }
        return member;
    }

    private Map<Long, String> maskedNames(List<UserProfileEntity> profiles) {
        return accountClient.getMaskedNames(profiles.stream().map(UserProfileEntity::getId).toList()).names();
    }

    private AdminMemberDto.MemberSummary toSummary(UserProfileEntity profile, Map<Long, String> names) {
        return toSummary(profile, names.get(profile.getId()));
    }

    private AdminMemberDto.MemberSummary toSummary(UserProfileEntity profile, String maskedName) {
        return new AdminMemberDto.MemberSummary(profile.getUserUuid(), profile.getNickname(), maskedName, profile.getAccountStatus(),
                profile.getUsedServiceMode(), profile.getGender(), profile.getBirthDate(), profile.getJoinedAt(), profile.getLastLoginAt(),
                profile.getLastAccessAt(), profile.getDormantAt(), profile.getReportCount(), profile.getApproval(), introductionState(profile), profile.isDatingEnabled() ? acceptRate(profile.getId()) : null);
    }

    private AdminMemberDto.IntroductionState introductionState(UserProfileEntity profile) {
        if (!profile.isDatingEnabled() || profile.getAccountStatus() != UserStatusCode.NORMAL) {
            return null;
        }
        // 소개에서 빼는 기준과 같다 (UserRecommendationRepository)
        if (profile.getLastAccessAt() != null && !profile.getLastAccessAt().isAfter(LocalDateTime.now(clock).minusDays(7))) {
            return AdminMemberDto.IntroductionState.INACTIVE;
        }
        return datingItemService.findMissing(profile, profile.getServiceMode()).isEmpty()
                ? AdminMemberDto.IntroductionState.RECEIVING : AdminMemberDto.IntroductionState.INCOMPLETE;
    }

    private Integer acceptRate(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<FriendRequestEntity> received = friendRequestRepository.findByModeAndReceiverUserIdAndRequestedAtAfter(MemberModeCode.DATING, userId, EPOCH);
        long accepted = received.stream().filter(r -> r.getAcceptedAt() != null).count();
        long total = received.stream().filter(r -> r.getAcceptedAt() != null || r.getRejectedAt() != null
                || r.getStatus() == FriendRequestStatusCode.PENDING && !r.isAnswerable(now)).count();
        return total == 0 ? null : (int) Math.round(accepted * 100.0 / total);
    }
}
