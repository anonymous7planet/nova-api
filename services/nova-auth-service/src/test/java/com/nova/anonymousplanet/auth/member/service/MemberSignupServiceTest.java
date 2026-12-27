package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateNicknameException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 예시 회원가입 단위 테스트 */
@ExtendWith(MockitoExtension.class)
class MemberSignupServiceTest {

    @Mock private MemberAccountService memberAccountService;
    @Mock private ServiceModeService serviceModeService;
    @Mock private SignupAgePolicy signupAgePolicy;
    @Mock private SignupEmailService signupEmailService;
    @Mock private SignupLimitService signupLimitService;
    @Mock private SignupApprovalService signupApprovalService;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserIntroductionRepository userIntroductionRepository;
    @Mock private UserHobbyRepository userHobbyRepository;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private MemberSignupService memberSignupService;

    @org.junit.jupiter.api.BeforeEach
    void serviceMode() {
        org.mockito.Mockito.lenient().when(serviceModeService.resolve(LocalDate.of(1990, 1, 1), ServiceModeCode.MATCH)).thenReturn(ServiceModeCode.MATCH);
    }

    private static final MemberAccountDto.Created ACCOUNT = new MemberAccountDto.Created(7L, "user-uuid", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district");

    private static MemberSignupDto.SignupRequest request() {
        YesNoCode yes = YesNoCode.values()[0];
        return new MemberSignupDto.SignupRequest(
                "user@example.com", "Password1!", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구",
                "별빛여행자", LocalDate.of(1990, 1, 1), GenderCode.values()[0], MbtiCode.values()[0], BloodTypeCode.values()[0],
                new BigDecimal("175.5"), EducationLevelCode.values()[0], "초", "중", "고", null, null,
                JobCategoryCode.values()[0], "개발자", ReligionCode.values()[0],
                yes, 0, null, yes, 0.0, null,
                BodyTypeCode.NORMAL, IncomeRangeCode.PRIVATE, MaritalStatusCode.SINGLE, YesNoCode.NO,
                MarriagePlanCode.WITHIN_2Y, SiblingOrderCode.FIRST,
                List.of(HobbyCode.TRAVEL, HobbyCode.MOVIE, HobbyCode.TRAVEL),
                List.of(new MemberSignupDto.IntroductionRequest("  주말에는  ", "  산책해요  "),
                        new MemberSignupDto.IntroductionRequest("취미", "영화 보기")),
                yes, yes, yes, yes, null, "ticket", ServiceModeCode.MATCH);
    }

    @Test
    @DisplayName("계정을 만든 뒤 그 계정의 프로필을 저장하고, 계정 uuid와 이메일로 가입 이벤트를 한 번 알린다")
    void savesProfileAndPublishes() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        ArgumentCaptor<UserProfileEntity> profile = ArgumentCaptor.forClass(UserProfileEntity.class);
        verify(userProfileRepository).save(profile.capture());
        assertThat(profile.getValue().getId()).isEqualTo(7L);
        assertThat(profile.getValue().getHeight()).isEqualByComparingTo("175.5");
        assertThat(profile.getValue().getMbti()).isEqualTo(MbtiCode.values()[0]);
        assertThat(profile.getValue().getServiceMode()).as("승인제가 꺼져 있으면 가입 직후 나이와 고른 값에 맞는 서비스").isEqualTo(ServiceModeCode.MATCH);
        assertThat(profile.getValue().getNickname()).isEqualTo("별빛여행자");
        assertThat(profile.getValue().getBodyType()).isEqualTo(BodyTypeCode.NORMAL);
        assertThat(profile.getValue().getIncomeRange()).isEqualTo(IncomeRangeCode.PRIVATE);
        assertThat(profile.getValue().getMaritalStatus()).isEqualTo(MaritalStatusCode.SINGLE);
        assertThat(profile.getValue().getHasChildren()).isEqualTo(YesNoCode.NO);
        assertThat(profile.getValue().getMarriagePlan()).isEqualTo(MarriagePlanCode.WITHIN_2Y);
        assertThat(profile.getValue().getSiblingOrder()).isEqualTo(SiblingOrderCode.FIRST);

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(UserEvent.Registered.class, registered -> {
            assertThat(registered.userUuid()).isEqualTo("user-uuid");
            assertThat(registered.email()).isEqualTo("user@example.com");
            assertThat(registered.registeredAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("가입할 수 없는 나이면 이메일 인증 확인도 계정 만들기도 하지 않는다")
    void rejectsAgeFirst() {
        org.mockito.Mockito.doThrow(new ForbiddenException(AuthErrorCode.SIGNUP_AGE_NOT_ALLOWED)).when(signupAgePolicy).check(LocalDate.of(1990, 1, 1));
        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(memberAccountService, signupEmailService, eventPublisher);
    }

    @Test
    @DisplayName("승인제를 켰으면 계정과 프로필을 승인 대기로 저장하고, 꺼져 있으면 계정 상태를 바꾸지 않는다")
    void waitsForApproval() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());
        verify(memberAccountService, never()).waitForApproval(any());

        when(signupApprovalService.isRequired()).thenReturn(true);
        memberSignupService.signup(request());
        verify(memberAccountService).waitForApproval(7L);
        ArgumentCaptor<UserProfileEntity> profile = ArgumentCaptor.forClass(UserProfileEntity.class);
        verify(userProfileRepository, org.mockito.Mockito.times(2)).save(profile.capture());
        assertThat(profile.getAllValues()).extracting(UserProfileEntity::getServiceMode).containsExactly(ServiceModeCode.MATCH, ServiceModeCode.NONE);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("자기소개는 앞뒤 공백을 지워 저장하고, 관심사는 같은 값을 한 번만 저장한다")
    void savesIntroductionsAndHobbies() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        ArgumentCaptor<List<UserIntroductionEntity>> intros = ArgumentCaptor.forClass(List.class);
        verify(userIntroductionRepository).saveAll(intros.capture());
        assertThat(intros.getValue()).extracting(UserIntroductionEntity::getTitle).containsExactly("주말에는", "취미");
        assertThat(intros.getValue()).extracting(UserIntroductionEntity::getContent).containsExactly("산책해요", "영화 보기");
        assertThat(intros.getValue()).allSatisfy(i -> assertThat(i.getUserId()).isEqualTo(7L));

        ArgumentCaptor<List<UserHobbyEntity>> hobbies = ArgumentCaptor.forClass(List.class);
        verify(userHobbyRepository).saveAll(hobbies.capture());
        assertThat(hobbies.getValue()).extracting(UserHobbyEntity::getHobby).containsExactly(HobbyCode.TRAVEL, HobbyCode.MOVIE);
    }

    @Test
    @DisplayName("이메일 인증을 확인하고, 가입이 끝나면 확인증을 버린다")
    void checksEmailVerification() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        verify(signupEmailService).checkVerified("user@example.com", "ticket");
        verify(signupEmailService).complete("user@example.com");
    }

    @Test
    @DisplayName("가입 자리가 없으면 프로필을 저장하지 않고, 가입 이벤트도 알리지 않으며, 이메일 확인증은 남긴다")
    void quotaFull() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);
        doThrow(new SignupQuotaFullException()).when(signupLimitService).checkForSignup(GenderCode.values()[0]);

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(SignupQuotaFullException.class);

        verify(userProfileRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(signupEmailService, never()).complete(any());
    }

    @Test
    @DisplayName("이메일 인증을 하지 않았으면 계정을 만들지 않는다")
    void emailNotVerified() {
        doThrow(new EmailNotVerifiedException()).when(signupEmailService).checkVerified("user@example.com", "ticket");

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(EmailNotVerifiedException.class);

        verify(memberAccountService, never()).register(any());
    }

    @Test
    @DisplayName("닉네임이 이미 있으면 409이고, 계정도 만들지 않는다")
    void duplicateNickname() {
        when(userProfileRepository.existsByNickname("별빛여행자")).thenReturn(true);

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(DuplicateNicknameException.class);

        verify(memberAccountService, never()).register(any());
        verify(signupEmailService, never()).complete(any()); // 확인증은 남아 다시 가입할 때 쓴다
        verify(userProfileRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("계정 만들기에 필요한 값을 빠짐없이 자기 자리에 넘긴다")
    void passesAccountValues() {
        when(memberAccountService.register(any())).thenReturn(ACCOUNT);

        memberSignupService.signup(request());

        YesNoCode yes = YesNoCode.values()[0];
        verify(memberAccountService).register(new UserAuthCommand.RegisterCommand(
                "user@example.com", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구",
                yes, yes, yes, yes));
    }

    @Test
    @DisplayName("이미 가입한 사람이면 프로필을 저장하지 않고 가입 이벤트도 알리지 않는다")
    void doesNothingWhenDuplicated() {
        when(memberAccountService.register(any())).thenThrow(new DuplicateEmailException());

        assertThatThrownBy(() -> memberSignupService.signup(request())).isInstanceOf(DuplicateEmailException.class);

        verify(userProfileRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @SuppressWarnings("deprecation")
    @DisplayName("가입 축하 메일 이벤트에는 템플릿이 쓰는 email만 담는다")
    void welcomeEmailHasOnlyEmail() {
        EmailSendEvent event = MemberSignupService.welcomeEmail("user@example.com");

        assertThat(event.email()).isEqualTo("user@example.com");
        assertThat(event.variables()).containsOnlyKeys("email");
    }
}
