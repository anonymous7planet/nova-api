package com.nova.anonymousplanet.auth.member.service;

import java.util.Map;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.MemberSortCode;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.MemberSpecifications;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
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
 * packageName : com.nova.anonymousplanet.auth.member.service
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
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMemberService {

    private static final Sort NEWEST_FIRST = MemberSortCode.JOINED.getSort();
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final UserProfileRepository userProfileRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final UserProfileImageRepository userProfileImageRepository;
    private final MemberAccountService memberAccountService;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;

    /** 회원 목록. 정렬을 정하지 않으면 최근 가입 순. 맞선 회원과, 탈퇴 뒤 개인정보를 지운 회원은 관리자 이상에게만 보인다 */
    public NovaPagingResponse<AdminMemberDto.MemberSummary> getMembers(UserInfo operator, AdminMemberDto.SearchRequest request) {
        if (request.isMatchOnly()) {
            AdminPermissions.requireAdmin(operator);
        }
        AdminMemberDto.SearchQuery query = request.toQuery(LocalDate.now(clock.withZone(DAY_ZONE)), encryptionProvider.hashForSearch(request.city()));
        Specification<UserProfileEntity> condition = MemberSpecifications.matches(query);
        if (operator == null || !operator.isAdminOrAbove()) {
            condition = condition.and(MemberSpecifications.notPurged()).and(MemberSpecifications.notMatchMember());
        }
        var profiles = userProfileRepository.findAll(condition, PageRequest.of(request.page(), request.size(), request.sort().getSort()));
        Map<Long, String> names = maskedNames(profiles.getContent());
        return NovaPagingUtils.from(profiles, profile -> toSummary(profile, names));
    }

    /** 이메일 또는 휴대폰 번호가 정확히 같은 회원. 일부만으로는 찾을 수 없다 */
    public List<AdminMemberDto.MemberSummary> findByContact(String contact) {
        List<Long> userIds = memberAccountService.findMemberIdsByContact(contact);
        if (userIds.isEmpty()) {
            return List.of();
        }
        List<UserProfileEntity> profiles = userProfileRepository.findAll(MemberSpecifications.hasIdIn(userIds), NEWEST_FIRST);
        Map<Long, String> names = maskedNames(profiles);
        return profiles.stream().map(profile -> toSummary(profile, names)).toList();
    }

    /** 회원 상세. 없는 회원과 관리자 계정은 404 */
    public AdminMemberDto.MemberDetail getMember(String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuid(userUuid)
                .orElseThrow(UserNotFoundException::new);
        Long userId = profile.getId();
        MemberAccountDto.Detail account = memberAccountService.getDetail(userId);
        return new AdminMemberDto.MemberDetail(
                toSummary(profile, account.account().name()), account.suspendedReason(), account.suspendedAt(), account.suspendedUntil(), profile.getWithdrawnAt(), account.purgedAt(),
                profile.getRejectedReason(), profile.getRejectedAt(),
                MemberProfileDto.MyInfoResponse.of(
                        account.account(),
                        profile,
                        userHobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserHobbyEntity::getHobby).toList(),
                        userIntroductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                                .map(i -> new MemberSignupDto.IntroductionRequest(i.getTitle(), i.getContent()))
                                .toList()),
                userProfileImageRepository.findByUserIdOrderBySortOrderAsc(userId).stream()
                        .map(ProfileImageDto.ImageResponse::from)
                        .toList());
    }

    private Map<Long, String> maskedNames(List<UserProfileEntity> profiles) {
        return memberAccountService.getMaskedNames(profiles.stream().map(UserProfileEntity::getId).toList());
    }

    private AdminMemberDto.MemberSummary toSummary(UserProfileEntity profile, Map<Long, String> names) {
        return toSummary(profile, names.get(profile.getId()));
    }

    private AdminMemberDto.MemberSummary toSummary(UserProfileEntity profile, String maskedName) {
        return new AdminMemberDto.MemberSummary(profile.getUserUuid(), profile.getNickname(), maskedName, profile.getAccountStatus(),
                profile.getUsedServiceMode(), profile.getGender(), profile.getBirthDate(), profile.getJoinedAt(), profile.getLastLoginAt(),
                profile.getReportCount(), profile.getApproval());
    }
}
