package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.DatingItemCode;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : DatingItemService
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개팅/맞선 필수 항목 검사. 다 채운 회원만 소개한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class DatingItemService {

    private final UserProfileImageRepository userProfileImageRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final UserIdealRepository userIdealRepository;

    /** 이 서비스를 쓰려면 더 채워야 하는 항목. 소개할 회원을 찾는 조건(UserRecommendationRepository.COMPLETE)과 같은 기준이다 */
    @Transactional(readOnly = true)
    public List<DatingItemCode> findMissing(UserProfileEntity profile, ServiceModeCode serviceMode) {
        return Arrays.stream(DatingItemCode.values())
                .filter(item -> !item.isMatchOnly() || serviceMode == ServiceModeCode.MATCH)
                .filter(item -> !isFilled(profile, item)).toList();
    }

    /** 하나라도 모자라면 400. 무엇이 모자란지는 내 모드 조회로 알려 준다 */
    public void requireComplete(UserProfileEntity profile, ServiceModeCode serviceMode) {
        if (!findMissing(profile, serviceMode).isEmpty()) {
            throw new BadRequestException(AuthErrorCode.DATING_ITEM_REQUIRED);
        }
    }

    private boolean isFilled(UserProfileEntity profile, DatingItemCode item) {
        Long userId = profile.getId();
        return switch (item) {
            case PHOTO -> userProfileImageRepository.countByUserId(userId) >= ProfileImageService.DATING_MIN_COUNT;
            case ID_PHOTO -> userProfileImageRepository.existsByUserIdAndIdPhoto(userId, YesNoCode.YES);
            case HOBBY -> userHobbyRepository.existsByUserId(userId);
            case INTRODUCTION -> userIntroductionRepository.existsByUserId(userId);
            case PREFERENCE -> userIdealRepository.existsById(userId); // 모두 "상관없음"이어도 한 번 저장했으면 된다
            case HEIGHT -> profile.getHeight() != null;
            case JOB -> profile.getJobCategory() != null;
            case SMOKING -> profile.getIsSmoker() != null;
            case DRINKING -> profile.getIsDrinker() != null;
            case EDUCATION -> profile.getEducationLevel() != null;
            case INCOME -> profile.getIncomeRange() != null;
            case BODY_TYPE -> profile.getBodyType() != null;
            case RELIGION -> profile.getReligion() != null;
            case MARITAL_STATUS -> profile.getMaritalStatus() != null;
            case CHILDREN -> profile.getHasChildren() != null;
            case MARRIAGE_PLAN -> profile.getMarriagePlan() != null;
            case SIBLING -> profile.getSiblingOrder() != null;
            case MBTI -> profile.getMbti() != null;
            case BLOOD_TYPE -> profile.getBloodType() != null;
        };
    }
}
