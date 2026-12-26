package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.auth.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.auth.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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

    @Transactional(readOnly = true)
    public PreferenceDto.Preference get(Long userId) {
        return userIdealRepository.findById(userId).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE);
    }

    @Transactional
    public PreferenceDto.Preference update(Long userId, PreferenceDto.Preference preference) {
        // 처음 저장할 때 두 번 눌러도 행이 하나만 생기도록 프로필을 먼저 잠근다
        userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        return save(userId, preference);
    }

    /** 보낸 묶음만 바꾼다. 처음이면 나머지는 상관없음으로 저장한다 */
    @Transactional
    public PreferenceDto.Preference patch(Long userId, PreferenceDto.PatchRequest request) {
        userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new); // 서로 다른 묶음을 동시에 저장해도 모두 남게 한다
        return save(userId, request.applyTo(get(userId)));
    }

    private PreferenceDto.Preference save(Long userId, PreferenceDto.Preference preference) {
        UserIdealEntity ideal = userIdealRepository.findById(userId).orElseGet(() -> UserIdealEntity.create(userId, preference));
        ideal.change(preference);
        return userIdealRepository.save(ideal).getPreference();
    }
}
