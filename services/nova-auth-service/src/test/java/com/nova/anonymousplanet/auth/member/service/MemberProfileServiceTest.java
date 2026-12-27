package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateNicknameException;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.DatingItemCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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

    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final UserProfileRepository profileRepository = mock(UserProfileRepository.class);
    private final UserHobbyRepository hobbyRepository = mock(UserHobbyRepository.class);
    private final UserIntroductionRepository introductionRepository = mock(UserIntroductionRepository.class);
    private final DatingItemService datingItems = mock(DatingItemService.class);
    private final MemberProfileService service = new MemberProfileService(accounts, profileRepository, hobbyRepository, introductionRepository, datingItems);

    private UserProfileEntity profile;

    @BeforeEach
    void setUp() {
        profile = UserProfileEntity.create(new MemberAccountDto.Created(7L, "uuid-7", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district"), new MemberCommand.UserProfileCommand(
                "예전닉", GenderCode.values()[0], LocalDate.of(1990, 1, 1), new BigDecimal("175.5"), MbtiCode.values()[0], BloodTypeCode.values()[0],
                EducationLevelCode.values()[0], null, null, null, null, null, JobCategoryCode.values()[0], "개발자", ReligionCode.values()[0],
                YesNoCode.NO, 0, null, YesNoCode.NO, 0.0, null,
                BodyTypeCode.NORMAL, IncomeRangeCode.PRIVATE, MaritalStatusCode.SINGLE, YesNoCode.NO, MarriagePlanCode.UNDECIDED, SiblingOrderCode.ONLY));
        when(profileRepository.findById(7L)).thenReturn(Optional.of(profile));
        when(accounts.getAccount(7L)).thenReturn(new AccountDto.AccountResponse("uuid-7", "a@b.c", "홍길동", "010", "서울", "강남구", null, null));
    }

    private static MemberProfileDto.ProfileUpdateRequest request(String nickname) {
        return new MemberProfileDto.ProfileUpdateRequest(
                "부산", "해운대구", nickname, MbtiCode.values()[1], BloodTypeCode.values()[1], new BigDecimal("180.0"),
                EducationLevelCode.values()[1], null, null, null, "부산대", "경영", JobCategoryCode.values()[1], "디자이너", ReligionCode.values()[1],
                YesNoCode.YES, null, "전자담배", YesNoCode.YES, null, "와인",
                BodyTypeCode.SLIM, IncomeRangeCode.OVER_100M, MaritalStatusCode.DIVORCED, YesNoCode.YES, MarriagePlanCode.WITHIN_1Y, SiblingOrderCode.FIRST,
                List.of(HobbyCode.WINE, HobbyCode.TRAVEL, HobbyCode.WINE),
                List.of(new MemberSignupDto.IntroductionRequest("  제목  ", "  내용  ")));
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
        verify(accounts).changeAddress(7L, "부산", "해운대구");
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
        verify(accounts, never()).changeAddress(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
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
        assertThat(info.introductions()).containsExactly(new MemberSignupDto.IntroductionRequest("제목", "내용"));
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
        when(profileRepository.findForUpdate(7L)).thenReturn(Optional.of(profile));

        service.patchProfile(7L, patch(new MemberProfileDto.JobGroup(JobCategoryCode.values()[1], null, IncomeRangeCode.OVER_100M), null));

        assertThat(profile.getJobCategory()).isEqualTo(JobCategoryCode.values()[1]);
        assertThat(profile.getJobDetail()).isNull();
        assertThat(profile.getIncomeRange()).isEqualTo(IncomeRangeCode.OVER_100M);
        assertThat(profile.getNickname()).isEqualTo("예전닉");
        assertThat(profile.getBodyType()).isEqualTo(BodyTypeCode.NORMAL);
        assertThat(profile.getReligion()).isEqualTo(ReligionCode.values()[0]);
        verify(hobbyRepository, never()).deleteAllByUserId(7L);
        verify(introductionRepository, never()).deleteAllByUserId(7L);
        verify(accounts, never()).changeAddress(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("묶음별 수정: 여러 묶음을 함께 바꿀 수 있고, 흡연량·주량을 비우면 0이다")
    void patchGroups() {
        when(profileRepository.findForUpdate(7L)).thenReturn(Optional.of(profile));

        service.patchProfile(7L, new MemberProfileDto.ProfilePatchRequest(new MemberProfileDto.BasicGroup("새닉", "부산", "해운대구"), null, null,
                new MemberProfileDto.AppearanceGroup(new BigDecimal("180.0"), null, MbtiCode.values()[1], null), null,
                new MemberProfileDto.LifestyleGroup(YesNoCode.YES, null, "전자담배", YesNoCode.YES, null, "와인", null),
                new MemberProfileDto.EducationGroup(EducationLevelCode.values()[1], null, null, null, "부산대", "경영"),
                new MemberProfileDto.FamilyGroup(MaritalStatusCode.DIVORCED, YesNoCode.YES, MarriagePlanCode.WITHIN_1Y, SiblingOrderCode.FIRST)));

        assertThat(profile.getNickname()).isEqualTo("새닉");
        verify(accounts).changeAddress(7L, "부산", "해운대구");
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
        when(profileRepository.findForUpdate(7L)).thenReturn(Optional.of(profile));
        MemberProfileDto.ProfilePatchRequest noHobby = patch(null, new MemberProfileDto.HobbyGroup(null));
        service.patchProfile(7L, noHobby); // 모드가 꺼져 있으면 비울 수 있다
        org.mockito.Mockito.verifyNoInteractions(datingItems);

        profile.changeMode(com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING, true);
        when(datingItems.findMissing(profile, profile.getServiceMode())).thenReturn(List.of(DatingItemCode.PHOTO), List.of(DatingItemCode.PHOTO, DatingItemCode.HOBBY));
        assertThatThrownBy(() -> service.patchProfile(7L, noHobby))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.DATING_ITEM_CLEARED));

        when(datingItems.findMissing(profile, profile.getServiceMode())).thenReturn(List.of(DatingItemCode.PHOTO, DatingItemCode.HOBBY));
        assertThat(service.patchProfile(7L, noHobby)).isNotNull();
    }

    @Test
    @DisplayName("묶음별 수정: 남의 닉네임은 409, 로그인 정보가 없으면 401, 프로필이 없으면 404")
    void patchRejected() {
        when(profileRepository.findForUpdate(7L)).thenReturn(Optional.of(profile));
        when(profileRepository.existsByNicknameAndIdNot("남의닉", 7L)).thenReturn(true);
        MemberProfileDto.ProfilePatchRequest request = new MemberProfileDto.ProfilePatchRequest(
                new MemberProfileDto.BasicGroup("남의닉", "부산", "해운대구"), null, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.patchProfile(7L, request)).isInstanceOf(DuplicateNicknameException.class);
        assertThat(profile.getNickname()).isEqualTo("예전닉");
        assertThatThrownBy(() -> service.patchProfile(null, request)).isInstanceOf(NotFoundTokenException.class);
        assertThatThrownBy(() -> service.patchProfile(99L, request)).isInstanceOf(UserNotFoundException.class);
    }
}
