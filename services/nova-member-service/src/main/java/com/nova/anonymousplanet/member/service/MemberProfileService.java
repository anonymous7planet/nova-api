package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import com.nova.anonymousplanet.member.repository.UserSpecialtyRepository;
import com.nova.anonymousplanet.member.entity.UserSpecialtyEntity;
import com.nova.anonymousplanet.member.dto.v1.AccountDto;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Isolation;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.member.exception.user.DuplicateNicknameException;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.DatingItemCode;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import java.util.LinkedHashSet;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberProfileService
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 (예시 도메인). 계정 정보·사는 곳은 UserAuthService 가 맡는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      프로필 만들기(가입 2단계) 추가
 * 2026-12-27      Jinhong Min      프로필은 닉네임·사진·관심사만으로 만들고, 전체 수정도 필수 항목을 비우지 못하게 함
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberProfileService {

    private final AccountInternalClient accountClient;
    private final ApplicationEventPublisher eventPublisher;
    private final UserProfileRepository userProfileRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserSpecialtyRepository userSpecialtyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final DatingItemService datingItemService;
    private final ServiceModeService serviceModeService;
    private final ProfileImageService profileImageService;

    /**
     * 내 정보: 계정 정보 + 프로필 + 관심사 + 자기소개
     */
    @Transactional(readOnly = true)
    public MemberProfileDto.MyInfoResponse getMyInfo(Long userId) {
        UserProfileEntity profile = findProfile(userId);
        return MemberProfileDto.MyInfoResponse.of(
                AccountDto.AccountResponse.from(accountClient.getMyAccount()),
                profile,
                userHobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserHobbyEntity::getHobby).toList(),
                userIntroductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                        .map(i -> new MemberProfileDto.IntroductionRequest(i.getTitle(), i.getContent()))
                        .toList(),
                userSpecialtyRepository.findByUserIdOrderByIdAsc(userId).stream().map(UserSpecialtyEntity::getSpecialty).toList());
    }

    /**
     * 가입한 회원의 프로필을 처음 저장한다 (가입 2단계). 생년월일·성별·사는 곳은 계정에서 가져온다.
     * 계정이 승인 대기면 프로필도 대기로 시작한다.
     * 친구찾기만 켜진 상태로 시작한다. 나머지 항목은 프로필 수정으로 채우고, 그 뒤에 소개팅/맞선을 켠다.
     * READ_COMMITTED: 같은 요청이 동시에 오면 뒤에 온 쪽이 계정 잠금을 기다렸다가, 먼저 저장된 프로필을 보고 409 가 되게 한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MemberProfileDto.MyInfoResponse createProfile(Long userId, MemberProfileDto.ProfileCreateRequest request) {
        if (userId == null) {
            throw new NotFoundTokenException();
        }
        AccountInternalDto.ProfileSource account = accountClient.getProfileSource(userId);
        if (userProfileRepository.existsById(userId)) {
            throw new ConflictException(MemberErrorCode.PROFILE_ALREADY_EXISTS);
        }
        if (userProfileRepository.existsByNickname(request.nickname())) {
            // 위의 확인 뒤에 같은 회원의 다른 요청이 저장을 끝냈으면, 그 닉네임은 내 것이다
            if (userProfileRepository.existsById(userId)) {
                throw new ConflictException(MemberErrorCode.PROFILE_ALREADY_EXISTS);
            }
            throw new DuplicateNicknameException();
        }

        UserProfileEntity profile = UserProfileEntity.create(account,
                MemberCommand.UserProfileCommand.basic(request.nickname(), account.gender(), account.birthDate()));
        profile.selectMode(null, serviceModeService.resolve(account.birthDate(), null));
        if (account.status() == UserStatusCode.PENDING) { // 승인제: 관리자가 승인할 때까지 대기
            profile.waitForApproval();
        }
        insert(profile);
        saveHobbies(userId, request.toHobbies());
        // 같은 트랜잭션이라 사진이 잘못됐으면 프로필도 저장되지 않고, 저장이 취소되면 사진 파일도 지워진다
        profileImageService.replace(userId, request.photos(), null);
        eventPublisher.publishEvent(new NewProfileAccountSync.ProfileCreated(userId));
        return getMyInfo(userId);
    }

    /** 동시에 만들면 위의 확인을 함께 통과하므로, DB 의 중복 오류를 409 로 바꾼다 */
    private void insert(UserProfileEntity profile) {
        try {
            userProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException e) {
            String message = String.valueOf(e.getMostSpecificCause().getMessage());
            if (message.contains("PRIMARY")) {
                throw new ConflictException(MemberErrorCode.PROFILE_ALREADY_EXISTS);
            }
            throw e;
        }
    }

    /**
     * 프로필 수정 (전체 교체). 생년월일·성별은 바꾸지 않는다. 관심사·자기소개는 지우고 다시 넣는다.
     * 소개팅/맞선을 켠 회원은 채워 둔 필수 항목을 비울 수 없다 (patchProfile 과 같음)
     */
    @Transactional
    public MemberProfileDto.MyInfoResponse updateProfile(Long userId, MemberProfileDto.ProfileUpdateRequest request) {
        UserProfileEntity profile = lockProfile(userId);
        List<DatingItemCode> missing = findMissing(profile);
        if (userProfileRepository.existsByNicknameAndIdNot(request.nickname(), userId)) {
            throw new DuplicateNicknameException();
        }

        profile.update(request.toProfileCommand(profile.getGender(), profile.getBirthDate()));
        replaceHobbies(userId, request.toHobbies());
        replaceSpecialties(userId, request.specialties());
        replaceIntroductions(userId, request.toIntroductionsCommand());
        requireNotCleared(profile, missing);
        accountClient.changeMyAddress(new AccountInternalDto.AddressRequest(request.city(), request.district())); // 계정 변경은 마지막에

        return getMyInfo(userId);
    }

    /**
     * 프로필을 묶음별로 수정한다. 보내지 않은 묶음은 그대로 둔다.
     * 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400 이고 아무것도 바뀌지 않는다. 모르는 사이에 소개가 멈추지 않게 한다
     */
    @Transactional
    public MemberProfileDto.MyInfoResponse patchProfile(Long userId, MemberProfileDto.ProfilePatchRequest request) {
        UserProfileEntity profile = lockProfile(userId);
        List<DatingItemCode> missing = findMissing(profile);

        if (request.basic() != null) {
            if (userProfileRepository.existsByNicknameAndIdNot(request.basic().nickname(), userId)) {
                throw new DuplicateNicknameException();
            }
            profile.changeNickname(request.basic().nickname());
        }
        if (request.appearance() != null) {
            profile.changeAppearance(request.appearance());
        }
        if (request.job() != null) {
            profile.changeJob(request.job());
        }
        if (request.lifestyle() != null) {
            profile.changeLifestyle(request.lifestyle());
        }
        if (request.education() != null) {
            profile.changeEducation(request.education());
        }
        if (request.family() != null) {
            profile.changeFamily(request.family());
        }
        if (request.hobby() != null) {
            List<HobbyCode> hobbies = request.hobby().hobbies();
            replaceHobbies(userId, hobbies == null ? List.of() : List.copyOf(new LinkedHashSet<>(hobbies)));
            replaceSpecialties(userId, request.hobby().specialties());
        }
        if (request.introduction() != null) {
            List<MemberProfileDto.IntroductionRequest> introductions = request.introduction().introductions();
            replaceIntroductions(userId, introductions == null ? List.of() : introductions.stream()
                    .map(i -> new MemberCommand.UserIntroductionCommand(i.title().trim(), i.content().trim())).toList());
        }

        requireNotCleared(profile, missing);
        if (request.basic() != null) { // 계정 변경은 마지막에
            accountClient.changeMyAddress(new AccountInternalDto.AddressRequest(request.basic().city(), request.basic().district()));
        }
        return getMyInfo(userId);
    }

    /** 필수 항목을 비우는 사이에 모드를 켜지 못하도록 모드 변경과 같은 행을 잠근다 */
    private UserProfileEntity lockProfile(Long userId) {
        if (userId == null) {
            throw new NotFoundTokenException();
        }
        return userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
    }

    private List<DatingItemCode> findMissing(UserProfileEntity profile) {
        return profile.isDatingEnabled() ? datingItemService.findMissing(profile, profile.getServiceMode()) : List.of();
    }

    /** 고치기 전에는 채워져 있던 필수 항목이 비었으면 400 */
    private void requireNotCleared(UserProfileEntity profile, List<DatingItemCode> missingBefore) {
        if (!missingBefore.containsAll(findMissing(profile))) {
            throw new BadRequestException(MemberErrorCode.DATING_ITEM_CLEARED);
        }
    }

    private void replaceHobbies(Long userId, List<HobbyCode> hobbies) {
        userHobbyRepository.deleteAllByUserId(userId);
        saveHobbies(userId, hobbies);
    }

    private void saveHobbies(Long userId, List<HobbyCode> hobbies) {
        userHobbyRepository.saveAll(hobbies.stream().map(hobby -> UserHobbyEntity.create(userId, hobby)).toList());
    }

    /** null 이면 그대로 둔다 (특기를 모르는 예전 화면이 지우지 않게) */
    private void replaceSpecialties(Long userId, List<SpecialtyCode> specialties) {
        if (specialties == null) {
            return;
        }
        userSpecialtyRepository.deleteAllByUserId(userId);
        userSpecialtyRepository.saveAll(new LinkedHashSet<>(specialties).stream().map(s -> UserSpecialtyEntity.create(userId, s)).toList());
    }

    private void replaceIntroductions(Long userId, List<MemberCommand.UserIntroductionCommand> introductions) {
        userIntroductionRepository.deleteAllByUserId(userId);
        saveIntroductions(userId, introductions);
    }

    private void saveIntroductions(Long userId, List<MemberCommand.UserIntroductionCommand> introductions) {
        userIntroductionRepository.saveAll(introductions.stream()
                .map(c -> UserIntroductionEntity.create(userId, c.title(), c.content())).toList());
    }

    /** 로그인한 회원의 프로필. 프로필이 없는 계정(관리자 등)은 404 */
    private UserProfileEntity findProfile(Long userId) {
        if (userId == null) {
            throw new NotFoundTokenException(); // 게이트웨이를 거치지 않았거나 로그인 정보가 없다
        }
        return userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }
}
