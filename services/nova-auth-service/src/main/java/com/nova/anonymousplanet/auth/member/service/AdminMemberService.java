package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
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
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.util.MaskingUtils;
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
        return NovaPagingUtils.from(
                userProfileRepository.findAll(condition, PageRequest.of(request.page(), request.size(), request.sort().getSort())),
                this::toSummary);
    }

    /** 이메일 또는 휴대폰 번호가 정확히 같은 회원. 암호화해 저장하므로 해시로 비교하고, 일부만으로는 찾을 수 없다 */
    public List<AdminMemberDto.MemberSummary> findByContact(String contact) {
        String value = contact.trim();
        String normalized = value.contains("@") ? value : value.replaceAll("[-\\s]", ""); // 휴대폰은 숫자만 저장한다
        return userProfileRepository.findAll(MemberSpecifications.hasContactHash(encryptionProvider.hashForSearch(normalized)),
                        PageRequest.of(0, 2, NEWEST_FIRST))
                .map(this::toSummary)
                .getContent();
    }

    /** 회원 상세. 없는 회원과 관리자 계정은 404 */
    public AdminMemberDto.MemberDetail getMember(String userUuid) {
        UserProfileEntity profile = userProfileRepository.findByUserUuidAndUserRole(userUuid, UserRoleCode.USER)
                .orElseThrow(UserNotFoundException::new);
        UserEntity user = profile.getUser();
        Long userId = user.getId();
        return new AdminMemberDto.MemberDetail(
                toSummary(profile), user.getSuspendedReason(), user.getSuspendedAt(), user.getSuspendedUntil(), user.getWithdrawnAt(), user.getPurgedAt(),
                profile.getRejectedReason(), profile.getRejectedAt(),
                MemberProfileDto.MyInfoResponse.of(
                        maskedAccount(user),
                        profile,
                        userHobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserHobbyEntity::getHobby).toList(),
                        userIntroductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                                .map(i -> new MemberSignupDto.IntroductionRequest(i.getTitle(), i.getContent()))
                                .toList()),
                userProfileImageRepository.findByUserIdOrderBySortOrderAsc(userId).stream()
                        .map(ProfileImageDto.ImageResponse::from)
                        .toList());
    }

    private AdminMemberDto.MemberSummary toSummary(UserProfileEntity profile) {
        UserEntity user = profile.getUser();
        return new AdminMemberDto.MemberSummary(user.getUuid(), profile.getNickname(), maskedName(user), user.getStatus(),
                profile.getUsedServiceMode(), profile.getGender(), profile.getBirthDate(), user.getCreatedAt(), user.getLastLoginAt(),
                user.getReportCount(), profile.getApproval());
    }

    private String maskedName(UserEntity user) {
        return user.getPrivacy() == null ? null : MaskingUtils.name(encryptionProvider.decrypt(user.getPrivacy().getName()));
    }

    private AccountDto.AccountResponse maskedAccount(UserEntity user) {
        UserPrivacyEntity privacy = user.getPrivacy();
        boolean released = user.isIdentityReleased(); // 탈퇴 후 이메일·휴대폰을 비운 계정
        boolean purged = privacy == null; // 탈퇴하고 기간이 지나 개인정보를 모두 지운 계정
        return new AccountDto.AccountResponse(
                user.getUuid(),
                purged || released ? null : MaskingUtils.email(encryptionProvider.decrypt(privacy.getEmail())),
                maskedName(user),
                purged || released ? null : MaskingUtils.phone(encryptionProvider.decrypt(privacy.getPhoneNumber())),
                purged ? null : encryptionProvider.decrypt(privacy.getCity()),
                purged ? null : encryptionProvider.decrypt(privacy.getDistrict()),
                user.getLoginProvider(),
                new AccountDto.AgreementsResponse(user.getIsTermsAgreed(), user.getIsPrivacyAgreed(),
                        user.getIsLocationAgreed(), user.getIsMarketingAgreed()));
    }
}
