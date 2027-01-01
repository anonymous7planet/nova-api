package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : PreferenceService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이상형 조회와 변경. 다음에 새로 뽑는 소개부터 반영된다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class PreferenceService {

    private final UserIdealRepository userIdealRepository;
    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;

    @Transactional(readOnly = true)
    public PreferenceDto.Response get(Long userId) {
        ServiceModeCode mode = userProfileRepository.findById(userId).map(this::modeOf).orElse(ServiceModeCode.DATE);
        return response(mode, stored(userId));
    }

    @Transactional
    public PreferenceDto.Response update(Long userId, PreferenceDto.Preference preference) {
        // 처음 저장할 때 두 번 눌러도 행이 하나만 생기도록 프로필을 먼저 잠근다
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        ServiceModeCode mode = modeOf(profile);
        PreferenceRules.check(mode, preference, PreferenceRules.GROUPS);
        return response(mode, save(userId, preference));
    }

    /** 보낸 묶음만 바꾸고, 보낸 묶음만 다 정했는지 확인한다 */
    @Transactional
    public PreferenceDto.Response patch(Long userId, PreferenceDto.PatchRequest request) {
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new); // 서로 다른 묶음을 동시에 저장해도 모두 남게 한다
        ServiceModeCode mode = modeOf(profile);
        PreferenceDto.Preference changed = request.applyTo(stored(userId));
        PreferenceRules.check(mode, changed, request.groups());
        return response(mode, save(userId, changed));
    }

    private ServiceModeCode modeOf(UserProfileEntity profile) {
        return serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode());
    }

    /** 화면에 보이는 이상형 묶음을 모두 골랐는지 확인한다. 빈 묶음이 있으면 400 */
    @Transactional(readOnly = true)
    public void requireAll(Long userId, ServiceModeCode mode) {
        PreferenceRules.check(mode, stored(userId), PreferenceRules.GROUPS);
    }

    private PreferenceDto.Preference stored(Long userId) {
        return userIdealRepository.findById(userId).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE);
    }

    private static PreferenceDto.Response response(ServiceModeCode mode, PreferenceDto.Preference preference) {
        return new PreferenceDto.Response(preference, PreferenceRules.undecided(mode, preference));
    }

    private PreferenceDto.Preference save(Long userId, PreferenceDto.Preference preference) {
        UserIdealEntity ideal = userIdealRepository.findById(userId).orElseGet(() -> UserIdealEntity.create(userId, preference));
        ideal.change(preference);
        return userIdealRepository.save(ideal).getPreference();
    }
}
