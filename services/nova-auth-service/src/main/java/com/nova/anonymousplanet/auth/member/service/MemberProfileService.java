package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateNicknameException;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberProfileService
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 (예시 도메인). 계정 정보·사는 곳은 UserAuthService 가 맡는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberProfileService {

    private final UserAuthService userAuthService;
    private final UserProfileRepository userProfileRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserIntroductionRepository userIntroductionRepository;

    /**
     * 내 정보: 계정 정보 + 프로필 + 관심사 + 자기소개
     */
    @Transactional(readOnly = true)
    public MemberProfileDto.MyInfoResponse getMyInfo(Long userId) {
        UserProfileEntity profile = findProfile(userId);
        return MemberProfileDto.MyInfoResponse.of(
                userAuthService.getAccount(userId),
                profile,
                userHobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserHobbyEntity::getHobby).toList(),
                userIntroductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                        .map(i -> new MemberSignupDto.IntroductionRequest(i.getTitle(), i.getContent()))
                        .toList());
    }

    /**
     * 프로필 수정 (전체 교체). 생년월일·성별은 바꾸지 않는다. 관심사·자기소개는 지우고 다시 넣는다
     */
    @Transactional
    public MemberProfileDto.MyInfoResponse updateProfile(Long userId, MemberProfileDto.ProfileUpdateRequest request) {
        UserProfileEntity profile = findProfile(userId);
        if (userProfileRepository.existsByNicknameAndIdNot(request.nickname(), userId)) {
            throw new DuplicateNicknameException();
        }

        profile.update(request.toProfileCommand(profile.getGender(), profile.getBirthDate()));
        userAuthService.changeAddress(userId, request.city(), request.district());

        userHobbyRepository.deleteAllByUserId(userId);
        userHobbyRepository.saveAll(request.toHobbies().stream()
                .map(hobby -> UserHobbyEntity.create(profile.getUser(), hobby))
                .toList());
        userIntroductionRepository.deleteAllByUserId(userId);
        userIntroductionRepository.saveAll(request.toIntroductionsCommand().stream()
                .map(c -> UserIntroductionEntity.create(profile.getUser(), c.title(), c.content()))
                .toList());

        return getMyInfo(userId);
    }

    /** 로그인한 회원의 프로필. 프로필이 없는 계정(관리자 등)은 404 */
    private UserProfileEntity findProfile(Long userId) {
        if (userId == null) {
            throw new NotFoundTokenException(); // 게이트웨이를 거치지 않았거나 로그인 정보가 없다
        }
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
