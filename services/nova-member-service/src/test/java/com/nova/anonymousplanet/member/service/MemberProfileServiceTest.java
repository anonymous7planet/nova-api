package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.context.UserContext;
import org.springframework.mock.web.MockMultipartFile;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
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
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.sample.constant.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberProfileServiceTest
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberProfileServiceTest {

    private final AccountInternalClient accounts = mock(AccountInternalClient.class);
    private final UserProfileRepository profileRepository = mock(UserProfileRepository.class);
    private final UserHobbyRepository hobbyRepository = mock(UserHobbyRepository.class);
    private final UserIntroductionRepository introductionRepository = mock(UserIntroductionRepository.class);
    private final DatingItemService datingItems = mock(DatingItemService.class);
    private final ServiceModeService serviceModes = mock(ServiceModeService.class);
    private final ProfileImageService images = mock(ProfileImageService.class);
    private final MemberProfileService service = new MemberProfileService(accounts, mock(org.springframework.context.ApplicationEventPublisher.class), profileRepository, hobbyRepository, mock(com.nova.anonymousplanet.member.repository.UserSpecialtyRepository.class), introductionRepository, datingItems, serviceModes, images);

    private UserProfileEntity profile;

    @org.junit.jupiter.api.AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @BeforeEach
    void setUp() {
        UserContext.setUserInfo(new UserInfo(7L, "uuid-7", com.nova.anonymousplanet.core.constant.UserRoleCode.USER, UserStatusCode.NORMAL, "127.0.0.1"));
        profile = UserProfileEntity.create(new com.nova.anonymousplanet.client.account.AccountInternalDto.ProfileSource(7L, "uuid-7", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district", null, null), new MemberCommand.UserProfileCommand(
                "예전닉", GenderCode.values()[0], LocalDate.of(1990, 1, 1), new BigDecimal("175.5"), MbtiCode.values()[0], BloodTypeCode.values()[0],
                EducationLevelCode.values()[0], null, null, null, null, null, JobCategoryCode.values()[0], "개발자", ReligionCode.values()[0],
                YesNoCode.NO, 0, null, YesNoCode.NO, 0.0, null,
                BodyTypeCode.NORMAL, IncomeRangeCode.PRIVATE, MaritalStatusCode.SINGLE, YesNoCode.NO, MarriagePlanCode.UNDECIDED, SiblingOrderCode.ONLY, null, null, null, null, null, null));
        when(profileRepository.findById(7L)).thenReturn(Optional.of(profile));
        when(profileRepository.findForUpdate(7L)).thenReturn(Optional.of(profile));
        when(accounts.getMyAccount()).thenReturn(new AccountInternalDto.Account("uuid-7", "a@b.c", "홍길동", "010", "서울", "강남구", null,
                null, null, null, null));
    }

    private static MemberProfileDto.ProfileUpdateRequest request(String nickname) {
        return new MemberProfileDto.ProfileUpdateRequest(
                "부산", "해운대구", nickname, MbtiCode.values()[1], BloodTypeCode.values()[1], new BigDecimal("180.0"),
                EducationLevelCode.values()[1], null, null, null, "부산대", "경영", JobCategoryCode.values()[1], "디자이너", ReligionCode.values()[1],
                YesNoCode.YES, null, "전자담배", YesNoCode.YES, null, "와인",
                BodyTypeCode.SLIM, IncomeRangeCode.OVER_100M, MaritalStatusCode.DIVORCED, YesNoCode.YES, MarriagePlanCode.WITHIN_1Y, SiblingOrderCode.FIRST,
                List.of(HobbyCode.WINE, HobbyCode.TRAVEL, HobbyCode.WINE),
                List.of(new MemberProfileDto.IntroductionRequest("  제목  ", "  내용  ")), null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("프로필을 바꾸되 생년월일·성별은 그대로 두고, 사는 곳은 계정 쪽에 맡긴다")
    void updateProfile() {
        service.updateProfile(7L, request("새닉"));

        assertThat(profile.getNickname()).isEqualTo("새닉");
        assertThat(profile.getJobDetail()).isEqualTo("디자이너");
        assertThat(profile.getBodyType()).isEqualTo(BodyTypeCode.SLIM);
        assertThat(profile.getSmokingAmount()).as("비우면 0").isZero();
        assertThat(profile.getBirthDate()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(profile.getGender()).isEqualTo(GenderCode.values()[0]);
        verify(accounts).changeMyAddress(new AccountInternalDto.AddressRequest("부산", "해운대구"));
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("관심사·자기소개는 지운 뒤 다시 넣는다 (관심사 중복 제거, 자기소개 앞뒤 공백 제거)")
    void replacesHobbiesAndIntroductions() {
        service.updateProfile(7L, request("새닉"));

        InOrder order = inOrder(hobbyRepository, introductionRepository);
        order.verify(hobbyRepository).deleteAllByUserId(7L);
        ArgumentCaptor<List<UserHobbyEntity>> hobbies = ArgumentCaptor.forClass(List.class);
        order.verify(hobbyRepository).saveAll(hobbies.capture());
        order.verify(introductionRepository).deleteAllByUserId(7L);
        ArgumentCaptor<List<UserIntroductionEntity>> introductions = ArgumentCaptor.forClass(List.class);
        order.verify(introductionRepository).saveAll(introductions.capture());

        assertThat(hobbies.getValue()).extracting(UserHobbyEntity::getHobby).containsExactly(HobbyCode.WINE, HobbyCode.TRAVEL);
        assertThat(introductions.getValue()).extracting(UserIntroductionEntity::getTitle).containsExactly("제목");
        assertThat(introductions.getValue()).extracting(UserIntroductionEntity::getContent).containsExactly("내용");
    }

    @Test
    @DisplayName("다른 회원과 같은 닉네임이면 409이고 아무것도 바꾸지 않는다 (내 닉네임은 검사에서 뺀다)")
    void duplicateNickname() {
        when(profileRepository.existsByNicknameAndIdNot("남의닉", 7L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateProfile(7L, request("남의닉"))).isInstanceOf(DuplicateNicknameException.class);

        assertThat(profile.getNickname()).isEqualTo("예전닉");
        verify(accounts, never()).changeMyAddress(org.mockito.ArgumentMatchers.any());
        verify(hobbyRepository, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("내 정보는 계정 정보·프로필·관심사·자기소개를 모아 준다")
    void getMyInfo() {
        UserHobbyEntity hobby = UserHobbyEntity.create(null, HobbyCode.PET);
        UserIntroductionEntity introduction = UserIntroductionEntity.create(null, "제목", "내용");
        when(hobbyRepository.findByUserIdOrderByIdAsc(7L)).thenReturn(List.of(hobby));
        when(introductionRepository.findByUserIdOrderByIdAsc(7L)).thenReturn(List.of(introduction));

        MemberProfileDto.MyInfoResponse info = service.getMyInfo(7L);

        assertThat(info.account().email()).isEqualTo("a@b.c");
        assertThat(info.nickname()).isEqualTo("예전닉");
        assertThat(info.hobbies()).containsExactly(HobbyCode.PET);
        assertThat(info.introductions()).containsExactly(new MemberProfileDto.IntroductionRequest("제목", "내용"));
    }

    @Test
    @DisplayName("로그인 정보가 없으면 401, 프로필이 없는 계정(관리자 등)은 404")
    void notFound() {
        assertThatThrownBy(() -> service.getMyInfo(null)).isInstanceOf(NotFoundTokenException.class);
        assertThatThrownBy(() -> service.getMyInfo(99L)).isInstanceOf(UserNotFoundException.class);
    }

    private MemberProfileDto.ProfilePatchRequest patch(MemberProfileDto.JobGroup job, MemberProfileDto.HobbyGroup hobby) {
        return new MemberProfileDto.ProfilePatchRequest(null, hobby, null, null, job, null, null, null);
    }

    @Test
    @DisplayName("묶음별 수정: 보낸 묶음만 바뀌고, 묶음 안에서 뺀 항목은 비워지며, 나머지는 그대로다")
    void patchOnlySentGroup() {
        service.patchProfile(7L, patch(new MemberProfileDto.JobGroup(JobCategoryCode.values()[1], null, IncomeRangeCode.OVER_100M, null, null), null));

        assertThat(profile.getJobCategory()).isEqualTo(JobCategoryCode.values()[1]);
        assertThat(profile.getJobDetail()).isNull();
        assertThat(profile.getIncomeRange()).isEqualTo(IncomeRangeCode.OVER_100M);
        assertThat(profile.getNickname()).isEqualTo("예전닉");
        assertThat(profile.getBodyType()).isEqualTo(BodyTypeCode.NORMAL);
        assertThat(profile.getReligion()).isEqualTo(ReligionCode.values()[0]);
        verify(hobbyRepository, never()).deleteAllByUserId(7L);
        verify(introductionRepository, never()).deleteAllByUserId(7L);
        verify(accounts, never()).changeMyAddress(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("묶음별 수정: 여러 묶음을 함께 바꿀 수 있고, 흡연량·주량을 비우면 0이다")
    void patchGroups() {
        service.patchProfile(7L, new MemberProfileDto.ProfilePatchRequest(new MemberProfileDto.BasicGroup("새닉", "부산", "해운대구"), null, null,
                new MemberProfileDto.AppearanceGroup(new BigDecimal("180.0"), null, MbtiCode.values()[1], null), null,
                new MemberProfileDto.LifestyleGroup(YesNoCode.YES, null, "전자담배", YesNoCode.YES, null, "와인", null),
                new MemberProfileDto.EducationGroup(EducationLevelCode.values()[1], null, null, null, "부산대", "경영", null, null, null, null),
                new MemberProfileDto.FamilyGroup(MaritalStatusCode.DIVORCED, YesNoCode.YES, MarriagePlanCode.WITHIN_1Y, SiblingOrderCode.FIRST)));

        assertThat(profile.getNickname()).isEqualTo("새닉");
        verify(accounts).changeMyAddress(new AccountInternalDto.AddressRequest("부산", "해운대구"));
        assertThat(profile.getHeight()).isEqualByComparingTo("180");
        assertThat(profile.getMbti()).isEqualTo(MbtiCode.values()[1]);
        assertThat(profile.getBloodType()).isNull();
        assertThat(profile.getBodyType()).isNull();
        assertThat(profile.getSmokingAmount()).isZero();
        assertThat(profile.getDrinkingAmount()).isZero();
        assertThat(profile.getDrinkingType()).isEqualTo("와인");
        assertThat(profile.getReligion()).isNull();
        assertThat(profile.getUniversity()).isEqualTo("부산대");
        assertThat(profile.getMaritalStatus()).isEqualTo(MaritalStatusCode.DIVORCED);
        assertThat(profile.getSiblingOrder()).isEqualTo(SiblingOrderCode.FIRST);
        assertThat(profile.getJobDetail()).as("보내지 않은 묶음").isEqualTo("개발자");
    }

    @Test
    @DisplayName("묶음별 수정: 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400, 전부터 비어 있던 항목은 괜찮다")
    void patchCannotClearRequired() {
        MemberProfileDto.ProfilePatchRequest noHobby = patch(null, new MemberProfileDto.HobbyGroup(null, null));
        service.patchProfile(7L, noHobby); // 모드가 꺼져 있으면 비울 수 있다
        org.mockito.Mockito.verifyNoInteractions(datingItems);

        profile.changeMode(MemberModeCode.DATING, true);
        when(datingItems.findMissing(profile, profile.getServiceMode())).thenReturn(List.of(DatingItemCode.PHOTO), List.of(DatingItemCode.PHOTO, DatingItemCode.HOBBY));
        assertThatThrownBy(() -> service.patchProfile(7L, noHobby))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.DATING_ITEM_CLEARED));

        when(datingItems.findMissing(profile, profile.getServiceMode())).thenReturn(List.of(DatingItemCode.PHOTO, DatingItemCode.HOBBY));
        assertThat(service.patchProfile(7L, noHobby)).isNotNull();
    }

    @Test
    @DisplayName("묶음별 수정: 남의 닉네임은 409, 로그인 정보가 없으면 401, 프로필이 없으면 404")
    void patchRejected() {
        when(profileRepository.existsByNicknameAndIdNot("남의닉", 7L)).thenReturn(true);
        MemberProfileDto.ProfilePatchRequest request = new MemberProfileDto.ProfilePatchRequest(
                new MemberProfileDto.BasicGroup("남의닉", "부산", "해운대구"), null, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.patchProfile(7L, request)).isInstanceOf(DuplicateNicknameException.class);
        assertThat(profile.getNickname()).isEqualTo("예전닉");
        assertThatThrownBy(() -> service.patchProfile(null, request)).isInstanceOf(NotFoundTokenException.class);
        assertThatThrownBy(() -> service.patchProfile(99L, request)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    @DisplayName("전체 수정: 닉네임과 사는 곳만 보내도 되고 나머지는 비워진다. 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400")
    void updateCanClear() {
        MemberProfileDto.ProfileUpdateRequest onlyRequired = new MemberProfileDto.ProfileUpdateRequest("부산", "해운대구", "새닉",
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        service.updateProfile(7L, onlyRequired);
        assertThat(profile).extracting("nickname", "height", "mbti", "bloodType", "jobDetail", "isSmoker", "bodyType").containsExactly("새닉", null, null, null, null, null, null);

        profile.changeMode(MemberModeCode.DATING, true);
        when(datingItems.findMissing(profile, profile.getServiceMode())).thenReturn(List.of(), List.of(DatingItemCode.HEIGHT));
        assertThatThrownBy(() -> service.updateProfile(7L, onlyRequired))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.DATING_ITEM_CLEARED));
    }

    private static final MockMultipartFile PHOTO = new MockMultipartFile("photo", "a.png", "image/png", new byte[]{1});

    private static MemberProfileDto.ProfileCreateRequest createRequest(List<HobbyCode> hobbies) {
        return new MemberProfileDto.ProfileCreateRequest("별빛여행자", List.of(PHOTO, PHOTO, PHOTO), hobbies);
    }

    private static final LocalDate ACCOUNT_BIRTH = LocalDate.of(1992, 3, 4);

    private void account(UserStatusCode status, GenderCode gender) {
        when(accounts.getProfileSource(7L)).thenReturn(new AccountInternalDto.ProfileSource(7L, "uuid-7", status, null, null, "enc-city", "hash", "enc-district", gender, ACCOUNT_BIRTH));
        when(serviceModes.resolve(ACCOUNT_BIRTH, null)).thenReturn(ServiceModeCode.DATE);
    }

    private UserProfileEntity savedProfile() {
        ArgumentCaptor<UserProfileEntity> saved = ArgumentCaptor.forClass(UserProfileEntity.class);
        verify(profileRepository).saveAndFlush(saved.capture());
        return saved.getValue();
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("프로필 만들기: 닉네임·관심사(중복 제거)·사진을 저장하고, 친구찾기만 켜진 채 나머지 항목은 비어 있다")
    void create() {
        account(UserStatusCode.NORMAL, GenderCode.FEMALE);

        service.createProfile(7L, createRequest(List.of(HobbyCode.TRAVEL, HobbyCode.MOVIE, HobbyCode.TRAVEL)));

        UserProfileEntity saved = savedProfile();
        assertThat(saved).extracting("id", "userUuid", "nickname", "gender", "birthDate", "city", "serviceMode", "selectedMode", "accountStatus")
                .containsExactly(7L, "uuid-7", "별빛여행자", GenderCode.FEMALE, ACCOUNT_BIRTH, "enc-city", ServiceModeCode.DATE, null, UserStatusCode.NORMAL);
        assertThat(saved).extracting("height", "mbti", "bloodType", "jobCategory", "isSmoker").containsOnlyNulls();
        assertThat(saved.isDatingEnabled()).isFalse();
        assertThat(saved.isFriendEnabled()).isTrue();
        ArgumentCaptor<List<UserHobbyEntity>> hobbies = ArgumentCaptor.forClass(List.class);
        verify(hobbyRepository).saveAll(hobbies.capture());
        assertThat(hobbies.getValue()).extracting(UserHobbyEntity::getHobby).containsExactly(HobbyCode.TRAVEL, HobbyCode.MOVIE);
        InOrder order = inOrder(profileRepository, images);
        order.verify(profileRepository).saveAndFlush(any());
        order.verify(images).replace(7L, List.of(PHOTO, PHOTO, PHOTO), null);
    }

    @Test
    @DisplayName("프로필 만들기: 관심사는 없어도 되고, 계정이 승인 대기면 프로필도 대기로 시작한다")
    void createWaiting() {
        account(UserStatusCode.PENDING, GenderCode.MALE);

        service.createProfile(7L, createRequest(null));

        assertThat(savedProfile()).extracting("accountStatus", "serviceMode").containsExactly(UserStatusCode.PENDING, ServiceModeCode.NONE);
    }

    @Test
    @DisplayName("프로필 만들기: 같은 요청이 동시에 와서 닉네임 확인 때 내 프로필이 이미 저장됐으면 닉네임 중복이 아니라 409(MEMBER-409-18)")
    void createdWhileChecking() {
        account(UserStatusCode.NORMAL, GenderCode.MALE);
        when(profileRepository.existsById(7L)).thenReturn(false, true);
        when(profileRepository.existsByNickname("별빛여행자")).thenReturn(true);

        assertThatThrownBy(() -> service.createProfile(7L, createRequest(null))).isInstanceOfSatisfying(ConflictException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.PROFILE_ALREADY_EXISTS));
    }

    @Test
    @DisplayName("프로필 만들기: 이미 있으면 409(MEMBER-409-18), 닉네임이 겹치면 409 이고 프로필도 사진도 저장하지 않는다")
    void createRejected() {
        account(UserStatusCode.NORMAL, GenderCode.MALE);
        when(profileRepository.existsByNickname("별빛여행자")).thenReturn(true);
        assertThatThrownBy(() -> service.createProfile(7L, createRequest(null))).isInstanceOf(DuplicateNicknameException.class);

        when(profileRepository.existsById(7L)).thenReturn(true);
        assertThatThrownBy(() -> service.createProfile(7L, createRequest(null))).isInstanceOfSatisfying(ConflictException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.PROFILE_ALREADY_EXISTS));
        assertThatThrownBy(() -> service.createProfile(null, createRequest(null))).isInstanceOf(NotFoundTokenException.class);
        verify(profileRepository, never()).save(any());
        verifyNoInteractions(images);
    }
}
