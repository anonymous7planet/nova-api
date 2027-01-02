package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import java.time.LocalDateTime;
import java.time.Clock;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.dto.v1.MemberModeDto;
import com.nova.anonymousplanet.member.dto.v1.ServiceModeDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberModeService
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 친구찾기와 소개팅/맞선 모드를 켜고 끈다. 꺼도 친구와 채팅은 남는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberModeService {

    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;
    private final DatingItemService datingItemService;
    private final MemberApplicationRepository applicationRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public MemberModeDto.ModesResponse get(Long userId) {
        return toResponse(userId, userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new));
    }

    @Transactional
    public MemberModeDto.ModesResponse change(Long userId, MemberModeCode mode, MemberModeDto.ChangeRequest request) {
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        if (mode == MemberModeCode.DATING && request.enabled()) {
            requireDatable(profile.getGender());
            if (request.serviceMode() != null) {
                serviceModeService.change(userId, request.serviceMode());
            }
            if (!profile.isDatingEnabled()) {
                if (applicationRepository.findFirstByUserIdAndStageOrderByIdDesc(userId, ApplicationStageCode.MATCH)
                        .filter(MemberApplicationEntity::isOpen).isPresent()) {
                    throw new ConflictException(MemberErrorCode.APPLICATION_UNDER_REVIEW); // 신청 취소만 할 수 있다
                }
                if (serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()) == ServiceModeCode.DATE
                        && !profile.canUseDating(LocalDateTime.now(clock))) {
                    throw new ConflictException(MemberErrorCode.DATING_APPLICATION_REQUIRED); // 신청해서 승인받아야 한다
                }
                datingItemService.requireComplete(profile, serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
                if (serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()) == ServiceModeCode.MATCH
                        && !profile.isMatchApproved()) {
                    throw new ConflictException(MemberErrorCode.MATCH_APPLICATION_REQUIRED);
                }
            }
        }
        if (!request.enabled() && !(mode == MemberModeCode.FRIEND ? profile.isDatingEnabled() : profile.isFriendEnabled())) {
            throw new BadRequestException(MemberErrorCode.MEMBER_MODE_REQUIRED); // 두 모드를 모두 끌 수 없다
        }
        if (mode == MemberModeCode.DATING && !request.enabled() && profile.isDatingEnabled()) {
            profile.endDating(LocalDateTime.now(clock));
        }
        profile.changeMode(mode, request.enabled());
        return toResponse(userId, profile);
    }

    /** 소개팅/맞선은 이성만 소개하므로, 성별이 남성·여성이 아니면 켤 수 없다 */
    public static void requireDatable(GenderCode gender) {
        if (!isDatable(gender)) {
            throw new BadRequestException(MemberErrorCode.DATING_GENDER_REQUIRED);
        }
    }

    private static boolean isDatable(GenderCode gender) {
        return gender == GenderCode.MALE || gender == GenderCode.FEMALE;
    }

    private MemberModeDto.ModesResponse toResponse(Long userId, UserProfileEntity profile) {
        ServiceModeDto.ServiceModeResponse service = serviceModeService.get(userId);
        return new MemberModeDto.ModesResponse(profile.isFriendEnabled(), profile.isDatingEnabled(), isDatable(profile.getGender()),
                service.serviceMode(), service.selectable(), service.selectable().stream()
                        .map(mode -> new MemberModeDto.RequirementResponse(mode, datingItemService.findMissing(profile, mode))).toList());
    }
}
