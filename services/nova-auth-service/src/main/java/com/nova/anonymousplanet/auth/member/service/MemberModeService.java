package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberModeDto;
import com.nova.anonymousplanet.auth.member.dto.v1.ServiceModeDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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
                datingItemService.requireComplete(profile, serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()));
            }
        }
        if (!request.enabled() && !(mode == MemberModeCode.FRIEND ? profile.isDatingEnabled() : profile.isFriendEnabled())) {
            throw new BadRequestException(AuthErrorCode.MEMBER_MODE_REQUIRED); // 두 모드를 모두 끌 수 없다
        }
        profile.changeMode(mode, request.enabled());
        return toResponse(userId, profile);
    }

    /** 소개팅/맞선은 이성만 소개하므로, 성별이 남성·여성이 아니면 켤 수 없다 */
    public static void requireDatable(GenderCode gender) {
        if (!isDatable(gender)) {
            throw new BadRequestException(AuthErrorCode.DATING_GENDER_REQUIRED);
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
