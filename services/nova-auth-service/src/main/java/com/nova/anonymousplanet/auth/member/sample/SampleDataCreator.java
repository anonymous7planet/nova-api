package com.nova.anonymousplanet.auth.member.sample;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.auth.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.auth.member.entity.ChatMessageEntity;
import com.nova.anonymousplanet.auth.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.auth.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.auth.member.entity.GuestInquiryEntity;
import com.nova.anonymousplanet.auth.member.entity.InquiryEntity;
import com.nova.anonymousplanet.auth.member.entity.MemberMemoEntity;
import com.nova.anonymousplanet.auth.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.auth.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserBlockEntity;
import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserNotificationEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.auth.member.repository.ChatMessageRepository;
import com.nova.anonymousplanet.auth.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.auth.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.InquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.MatchingWeightRepository;
import com.nova.anonymousplanet.auth.member.repository.MemberMemoRepository;
import com.nova.anonymousplanet.auth.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.auth.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserBlockRepository;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserNotificationRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.auth.member.service.FriendService;
import com.nova.anonymousplanet.auth.member.service.MatchScore;
import com.nova.anonymousplanet.auth.member.service.ProfileImageService;
import com.nova.anonymousplanet.auth.member.service.ServiceModeService;
import com.nova.anonymousplanet.auth.member.service.SurveyMatch;
import com.nova.anonymousplanet.auth.member.service.UserReportFileService;
import com.nova.anonymousplanet.auth.member.service.UserReportMessageService;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.sample
 * fileName : SampleDataCreator
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 회원·관리자와 활동(소개, 친구, 채팅, 신고, 제재, 문의, 알림, 메모, 설문)을 한 번에 만든다. 이름과 연락처는 모두 지어낸 값이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class SampleDataCreator {

    static final int MEMBER_COUNT = 60;
    /** 앞에서부터 정상 회원이고, 뒤는 승인 대기 5명, 반려 2명, 제재 3명, 탈퇴 2명이다 */
    private static final int NORMAL_COUNT = 48;
    private static final int REJECTED_FROM = 53;
    private static final int SANCTIONED_FROM = 55;
    private static final int WITHDRAWN_FROM = 58;
    /** 성별과 이용 서비스가 같은 정상 회원 수 */
    private static final int GROUP_SIZE = NORMAL_COUNT / 4;
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final int SURVEY_DAYS = 4;
    private static final int SURVEY_PER_DAY = 3;

    private static final String[] NICKNAME_HEADS = {"포근한", "맑은", "느긋한", "씩씩한", "다정한", "반짝이는", "용감한", "조용한", "즐거운", "푸른"};
    private static final String[] NICKNAME_TAILS = {"고래", "여우", "참새", "나무", "구름", "토끼"};
    private static final String[] FAMILY_NAMES = {"김", "이", "박", "최", "정", "강", "조", "윤", "장", "임", "한"};
    private static final String[] GIVEN_NAMES = {"하늘", "가람", "다온", "라온", "마루", "바다", "새벽", "아람", "이든", "초롱", "한결", "해솔", "보람"};
    private static final String[][] REGIONS = {{"서울", "강남구"}, {"서울", "마포구"}, {"경기", "성남시"}, {"서울", "송파구"}, {"인천", "연수구"}, {"부산", "해운대구"}, {"경기", "수원시"}};
    private static final String[][] JOBS = {{"OFFICE", "마케팅"}, {"PROFESSIONAL", "간호사"}, {"PUBLIC", "공무원"}, {"OFFICE", "백엔드 개발자"}, {"BUSINESS", "카페 운영"}, {"FREELANCER", "일러스트레이터"}, {"PROFESSIONAL", "약사"}};
    private static final String[][] INTRODUCTIONS = {
            {"쉬는 날에는 이렇게 보내요", "동네 카페에서 책을 읽거나 한강을 산책해요. 맛있는 빵집을 찾아다니는 것도 좋아합니다."},
            {"이런 사람을 만나고 싶어요", "대화가 편하고 약속을 잘 지키는 분이면 좋겠어요. 웃음 코드가 맞으면 더 좋고요."},
            {"요즘 빠져 있는 것", "주말마다 등산을 다녀요. 정상에서 먹는 김밥이 세상에서 제일 맛있습니다."},
            {"저를 소개할게요", "차분하다는 말을 자주 듣지만 친해지면 장난도 많이 쳐요. 오래 보면 더 재미있는 사람입니다."}};
    private static final String[] CHATS = {
            "안녕하세요! 친구 수락해 주셔서 감사해요 :)", "안녕하세요~ 소개 글이 재미있어서 바로 눌렀어요", "정말요? 쉬는 날에는 주로 뭐 하세요?",
            "카페에서 책 읽는 걸 좋아해요. 요즘은 등산도 시작했고요", "저도 등산 좋아해요! 최근에 어디 다녀오셨어요?", "지난주에 관악산 다녀왔어요. 날씨가 정말 좋았어요",
            "와 저도 가 보고 싶었는데! 초보도 갈 만한가요?", "네 천천히 가면 괜찮아요. 내려와서 파전도 먹었답니다", "파전 이야기하니까 배고프네요 ㅋㅋ", "다음에 같이 가실래요?"};
    private static final String[] GUEST_INQUIRY_NUMBERS = {"SAMP-2222-AAAA", "SAMP-3333-BBBB", "SAMP-4444-CCCC"};

    private final UserAuthService userAuthService;
    private final ServiceModeService serviceModeService;
    private final FriendService friendService;
    private final UserReportFileService reportFileService;
    private final UserReportMessageService reportMessageService;
    private final UserRepository userRepository;
    private final MemberAccountService memberAccountService;
    private final UserProfileRepository profileRepository;
    private final UserIntroductionRepository introductionRepository;
    private final UserHobbyRepository hobbyRepository;
    private final UserProfileImageRepository imageRepository;
    private final UserIdealRepository idealRepository;
    private final UserRecommendationRepository recommendationRepository;
    private final MatchingWeightRepository matchingWeightRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final UserNotificationRepository notificationRepository;
    private final UserBlockRepository blockRepository;
    private final UserReportRepository reportRepository;
    private final UserSanctionRepository sanctionRepository;
    private final InquiryRepository inquiryRepository;
    private final GuestInquiryRepository guestInquiryRepository;
    private final MemberMemoRepository memoRepository;
    private final SurveyQuestionRepository surveyQuestionRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final FileStorage fileStorage;
    private final EncryptionProvider encryptionProvider;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    private record Member(UserEntity user, UserProfileEntity profile, LocalDateTime joinedAt) {
        Long id() {
            return user.getId();
        }
    }

    /** 이미 만들었으면 아무것도 하지 않는다. 중간에 실패하면 모두 취소된다 */
    @Transactional
    public void create(String password) {
        if (userRepository.existsByEmailHash(encryptionProvider.hashForSearch(email(0)))) {
            log.info("샘플 데이터가 이미 있어 건너뜀");
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        List<UserEntity> admins = createAdmins(passwordEncoder.encode(password));
        Long managerId = admins.get(2).getId();
        Long adminId = admins.get(1).getId();
        List<Member> members = IntStream.range(0, MEMBER_COUNT).mapToObj(i -> createMember(i, password, now)).toList();

        createSurveys(members, now);
        for (int mode = 0; mode < 2; mode++) {
            createFriends(group(members, mode * 2), group(members, mode * 2 + 1), now);
        }
        createInquiries(members, managerId, passwordEncoder.encode(password), now);
        createMemos(members, managerId, now);
        createReports(members, managerId, adminId, now);
        members.forEach(member -> backdate(member, now));
        log.info("샘플 데이터를 만들었습니다: 회원 {}명, 관리자 {}명", members.size(), admins.size());
    }

    static String email(int index) {
        return "member%02d@example.com".formatted(index + 1);
    }

    /** 0: 남성 소개팅, 1: 여성 소개팅, 2: 남성 맞선, 3: 여성 맞선 */
    private static List<Member> group(List<Member> members, int group) {
        return IntStream.range(0, GROUP_SIZE).mapToObj(i -> members.get(i * 4 + group)).toList();
    }

    // ---------------------------------------------------------------- 관리자와 회원

    private List<UserEntity> createAdmins(String encodedPassword) {
        Map<UserRoleCode, String> loginIds = new LinkedHashMap<>();
        loginIds.put(UserRoleCode.SYSTEM, "samplesuper");
        loginIds.put(UserRoleCode.ADMIN, "sampleadmin");
        loginIds.put(UserRoleCode.MANAGER, "samplemanager");
        loginIds.put(UserRoleCode.ANALYST, "sampleanalyst");
        return loginIds.entrySet().stream().map(entry -> {
            String uuid = UUID.randomUUID().toString();
            String noContact = encryptionProvider.encrypt(UserEntity.noContact(uuid));
            UserEntity admin = UserEntity.createAdminUser(uuid, entry.getValue(), encodedPassword, entry.getKey());
            admin.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(noContact, noContact, null,
                    encryptionProvider.encrypt("샘플 " + entry.getKey().getDesc()), encryptionProvider.encrypt("-"),
                    encryptionProvider.hashForSearch("-"), encryptionProvider.encrypt("-")));
            return userRepository.save(admin);
        }).toList();
    }

    private Member createMember(int i, String password, LocalDateTime now) {
        boolean match = i % 4 >= 2;
        String[] region = REGIONS[i % REGIONS.length];
        LocalDateTime joinedAt = joinedAt(i, now);
        LocalDate birthDate = now.toLocalDate().minusYears(match ? 27 + i * 7 % 16 : 20 + i * 5 % 10).minusDays(30 + i * 11L % 300);
        ServiceModeCode mode = match ? ServiceModeCode.MATCH : ServiceModeCode.DATE;
        // 가입 API 를 거치지 않으므로 가입 이벤트와 환영 메일은 나가지 않는다
        UserEntity user = userAuthService.register(new UserAuthCommand.RegisterCommand(email(i), password,
                FAMILY_NAMES[i % FAMILY_NAMES.length] + GIVEN_NAMES[i % GIVEN_NAMES.length], "0100000%04d".formatted(i + 1),
                "sample-ci-%02d".formatted(i + 1), region[0], region[1], birthDate, genderOf(i),
                YesNoCode.YES, YesNoCode.YES, YesNoCode.YES, i % 3 == 0 ? YesNoCode.YES : YesNoCode.NO));
        UserProfileEntity profile = UserProfileEntity.create(profileSource(MemberAccountDto.Created.from(user)), profileOf(i, birthDate));
        profile.selectMode(mode, serviceModeService.resolve(birthDate, mode));
        profile.changeMode(MemberModeCode.DATING, true);
        profile.changeMode(MemberModeCode.FRIEND, i % 3 != 2);
        if (i >= NORMAL_COUNT && i < SANCTIONED_FROM) {
            user.waitForApproval();
            profile.waitForApproval();
        }
        if (i >= REJECTED_FROM && i < SANCTIONED_FROM) {
            LocalDateTime rejectedAt = joinedAt.plusHours(6);
            profile.reject("얼굴을 알아볼 수 있는 사진으로 바꿔 주세요.", rejectedAt);
            notify(user.getId(), NotificationTypeCode.SIGNUP_REJECTED, null, null, rejectedAt);
        }
        profileRepository.save(profile);

        for (int n = 0; n < 2; n++) {
            String[] introduction = INTRODUCTIONS[(i + n) % INTRODUCTIONS.length];
            introductionRepository.save(UserIntroductionEntity.create(user.getId(), introduction[0], introduction[1]));
        }
        HobbyCode[] hobbies = HobbyCode.values();
        for (int n = 0; n < 3; n++) {
            hobbyRepository.save(UserHobbyEntity.create(user.getId(), hobbies[(i / 4 + n * 4) % hobbies.length]));
        }
        idealRepository.save(UserIdealEntity.create(user.getId(), PreferenceDto.Preference.NONE));
        for (int n = 1; n <= ProfileImageService.DATING_MIN_COUNT; n++) {
            String key = user.getUuid() + "/" + UUID.randomUUID() + ".jpg";
            saveFile(key, SampleImages.jpeg(i * 3 + n));
            imageRepository.save(UserProfileImageEntity.create(user.getId(), key, n, n == ProfileImageService.DATING_MIN_COUNT));
        }
        if (i >= WITHDRAWN_FROM) {
            user.withdraw(now.minusDays(3L * (i - WITHDRAWN_FROM + 1)));
        }
        return new Member(user, profile, joinedAt);
    }

    /** 최근 30일에 나눠 가입한다. 직접 로그인해 볼 앞의 4명은 가장 먼저, 승인 대기 회원은 최근에 가입한다 */
    private static LocalDateTime joinedAt(int i, LocalDateTime now) {
        if (i < 4 || i >= SANCTIONED_FROM) {
            return now.minusDays(29).plusHours(i % 4);
        }
        return i < NORMAL_COUNT ? now.minusDays(3 + i * i % 26).minusHours(i % 10) : now.minusHours(8L + (i - NORMAL_COUNT) * 9L);
    }

    private static GenderCode genderOf(int i) {
        return i % 2 == 0 ? GenderCode.MALE : GenderCode.FEMALE;
    }

    private static MemberCommand.UserProfileCommand profileOf(int i, LocalDate birthDate) {
        boolean male = i % 2 == 0;
        boolean smoker = i % 9 == 4;
        boolean drinker = i % 3 != 0;
        String[] job = JOBS[i % JOBS.length];
        return new MemberCommand.UserProfileCommand(
                NICKNAME_HEADS[i % NICKNAME_HEADS.length] + NICKNAME_TAILS[i / NICKNAME_HEADS.length],
                genderOf(i), birthDate, BigDecimal.valueOf((male ? 170 : 157) + i % 13),
                MbtiCode.values()[i % 16], BloodTypeCode.values()[i % 4 * 2],
                i % 5 == 0 ? EducationLevelCode.MASTER : EducationLevelCode.UNIVERSITY_4Y, null, null, null, "샘플대학교", "경영학",
                JobCategoryCode.valueOf(job[0]), job[1], ReligionCode.values()[i % 4],
                smoker ? YesNoCode.YES : YesNoCode.NO, smoker ? 5 : 0, smoker ? "전자담배" : null,
                drinker ? YesNoCode.YES : YesNoCode.NO, drinker ? 0.5 : 0.0, drinker ? "맥주" : null,
                BodyTypeCode.values()[i % BodyTypeCode.values().length], IncomeRangeCode.values()[i % IncomeRangeCode.values().length],
                i % 11 == 10 ? MaritalStatusCode.DIVORCED : MaritalStatusCode.SINGLE, YesNoCode.NO,
                MarriagePlanCode.values()[i % MarriagePlanCode.values().length], SiblingOrderCode.values()[i % SiblingOrderCode.values().length]);
    }

    // ---------------------------------------------------------------- 설문

    /** 맞선 회원이 어제까지 나흘 동안 하루 3개씩 답했다. 오늘 답할 문항은 남겨 둔다 */
    private void createSurveys(List<Member> members, LocalDateTime now) {
        List<SurveyQuestionEntity> questions = surveyQuestionRepository.saveAll(SampleSurveyQuestions.create(surveyQuestionRepository.findLastOrder()));
        LocalDate today = koreanDate(now);
        for (int group = 2; group <= 3; group++) {
            List<Member> answerers = group(members, group);
            for (int k = 0; k < answerers.size(); k++) {
                for (int q = 0; q < SURVEY_DAYS * SURVEY_PER_DAY; q++) {
                    LocalDate day = today.minusDays(SURVEY_DAYS - q / SURVEY_PER_DAY);
                    if (!day.isBefore(koreanDate(answerers.get(k).joinedAt()))) {
                        int choice = (k % 3 + ((k + q) % 5 == 4 ? 1 : 0)) % 4 + 1; // 세 가지 성향으로 나누고 가끔 다르게 답한다
                        surveyAnswerRepository.save(SurveyAnswerEntity.create(answerers.get(k).id(), questions.get(q).getId(), choice, day));
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- 소개, 친구, 채팅

    private void createFriends(List<Member> men, List<Member> women, LocalDateTime now) {
        for (int k = 0; k < GROUP_SIZE; k++) {
            befriend(men.get(k), women.get(k), k, now);
            Member requester = k % 2 == 0 ? men.get(k) : women.get((k + 1) % GROUP_SIZE);
            Member receiver = k % 2 == 0 ? women.get((k + 1) % GROUP_SIZE) : men.get(k);
            FriendRequestEntity request = request(requester, receiver, k, now);
            if (k % 4 == 1) {
                request.reject(request.getRequestedAt().plusHours(2));
            } else if (k % 4 == 2) {
                request.cancel(request.getRequestedAt().plusHours(2));
            }
            if (k > 0) { // 소개만 받은 사이. 직접 로그인해 볼 회원은 오늘 소개받을 사람을 남긴다
                recommend(men.get(k), women.get((k + 3) % GROUP_SIZE), k, k % 2 == 0, laterJoined(men.get(k), women.get((k + 3) % GROUP_SIZE)).plusHours(5));
            }
        }
        // 직접 로그인해 볼 회원이 받은 요청
        request(women.get(7), men.get(0), 0, now);
        request(men.get(7), women.get(0), 1, now);
        blockRepository.save(UserBlockEntity.create(men.get(5).id(), women.get(9).id()));
    }

    private void befriend(Member requester, Member receiver, int k, LocalDateTime now) {
        FriendRequestEntity request = request(requester, receiver, k + 20, now);
        LocalDateTime acceptedAt = request.getRequestedAt().plusHours(1);
        request.accept(acceptedAt);
        ChatRoomEntity room = chatRoomRepository.save(ChatRoomEntity.open(MemberModeCode.DATING, requester.id(), receiver.id(), acceptedAt));
        notify(requester.id(), NotificationTypeCode.FRIEND_ACCEPTED, receiver.id(), room.getId(), acceptedAt);

        int count = k == 0 ? CHATS.length : k % CHATS.length;
        for (int n = 0; n < count; n++) {
            Member sender = n % 2 == 0 ? requester : receiver;
            LocalDateTime sentAt = acceptedAt.plusMinutes(5L * (n + 1));
            ChatMessageEntity message;
            if (k == 0 && n == 7) {
                String key = "chats/" + room.getId() + "/" + UUID.randomUUID() + ".jpg";
                saveFile(key, SampleImages.jpeg(500));
                message = chatMessageRepository.save(ChatMessageEntity.image(room.getId(), sender.id(), key, sentAt));
            } else {
                message = chatMessageRepository.save(ChatMessageEntity.text(room.getId(), sender.id(), encryptionProvider.encrypt(CHATS[n]), sentAt));
            }
            room.sent(message.getId(), sentAt);
            if (n < count - 2) { // 마지막 두 개는 아직 읽지 않았다
                room.read(requester.id(), message.getId());
                room.read(receiver.id(), message.getId());
            }
        }
    }

    /** 소개받고 요청을 보낸다. 되도록 최근 며칠에 나눈다 */
    private FriendRequestEntity request(Member requester, Member receiver, int k, LocalDateTime now) {
        LocalDateTime earliest = laterJoined(requester, receiver).plusHours(3);
        LocalDateTime spread = now.minusDays(1 + k * 5L % 12).minusHours(k % 9);
        LocalDateTime requestedAt = earliest.isAfter(spread) ? earliest : spread;
        recommend(requester, receiver, k, true, requestedAt.minusMinutes(10));
        FriendRequestEntity request = friendRequestRepository.save(FriendRequestEntity.create(MemberModeCode.DATING, requester.id(), receiver.id(), requestedAt));
        notify(receiver.id(), NotificationTypeCode.FRIEND_REQUEST_RECEIVED, requester.id(), request.getId(), requestedAt);
        return request;
    }

    private void recommend(Member member, Member target, int k, boolean viewed, LocalDateTime at) {
        MatchScore score = new MatchScore(k % 5 * 10, k * 7 % 26, k % 3 * 10, k % 4 * 5, new SurveyMatch(0, 0, List.of()));
        UserRecommendationEntity recommendation = UserRecommendationEntity.create(member.id(), target.id(), koreanDate(at), 1, score, matchingWeightRepository.getCurrent().getId(), false);
        if (viewed) {
            recommendation.markViewed(at);
        }
        recommendationRepository.save(recommendation);
    }

    private static LocalDateTime laterJoined(Member a, Member b) {
        return a.joinedAt().isAfter(b.joinedAt()) ? a.joinedAt() : b.joinedAt();
    }

    // ---------------------------------------------------------------- 신고와 제재

    private void createReports(List<Member> members, Long managerId, Long adminId, LocalDateTime now) {
        List<Member> men = group(members, 0);
        List<Member> women = group(members, 1);
        // 채팅한 사이의 신고라서 대화도 함께 저장된다
        report(women.get(6), men.get(6), ReportReasonCode.ABUSE, "대화 중에 욕설을 했습니다.", now.minusHours(20));
        report(men.get(8), women.get(10), ReportReasonCode.SPAM, "계속 광고 링크를 보냅니다.", now.minusHours(5));
        UserReportEntity reviewed = report(women.get(4), men.get(9), ReportReasonCode.FAKE_PROFILE, "사진이 다른 사람 같습니다.", now.minusDays(2));
        reviewed.review(ReportReasonCode.FAKE_PROFILE, ReportReasonCode.FAKE_PROFILE.getPoints(), null, "사진 도용이 의심되어 확정을 요청합니다.", managerId, now.minusDays(1));
        UserReportEntity rejected = report(men.get(2), women.get(8), ReportReasonCode.OTHER, "답장을 늦게 합니다.", now.minusDays(2));
        rejected.reject("위반으로 볼 수 없습니다.", managerId, now.minusDays(1));

        // 유효 점수 2점: 경고, 3점: 15일 정지, 6점: 30일 정지, 10점: 영구 정지 검토
        sanction(women.get(2), men.get(4), ReportReasonCode.FAKE_PROFILE, 0, SanctionTypeCode.WARNING, 0, managerId, adminId, now.minusDays(1));
        sanction(group(members, 2).get(1), members.get(SANCTIONED_FROM), ReportReasonCode.THREAT, 0, SanctionTypeCode.SUSPENSION, 15, managerId, adminId, now.minusDays(4));
        Member repeated = members.get(SANCTIONED_FROM + 1);
        sanction(women.get(1), repeated, ReportReasonCode.SEXUAL_HARASSMENT, 0, SanctionTypeCode.SUSPENSION, 15, managerId, adminId, now.minusDays(18));
        sanction(women.get(3), repeated, ReportReasonCode.SEXUAL_HARASSMENT, 3, SanctionTypeCode.SUSPENSION, 30, managerId, adminId, now.minusDays(2));
        Member worst = members.get(SANCTIONED_FROM + 2);
        sanction(men.get(2), worst, ReportReasonCode.THREAT, 0, SanctionTypeCode.SUSPENSION, 15, managerId, adminId, now.minusDays(20));
        sanction(men.get(3), worst, ReportReasonCode.THREAT, 3, SanctionTypeCode.SUSPENSION, 30, managerId, adminId, now.minusDays(12));
        sanction(men.get(4), worst, ReportReasonCode.SPAM, 6, SanctionTypeCode.SUSPENSION, 30, managerId, adminId, now.minusDays(8));
        sanction(men.get(5), worst, ReportReasonCode.SEXUAL_HARASSMENT, 7, SanctionTypeCode.PERMANENT_REVIEW, 30, managerId, adminId, now.minusDays(1));
    }

    private UserReportEntity report(Member reporter, Member reported, ReportReasonCode reason, String description, LocalDateTime at) {
        UserReportEntity report = reportRepository.save(UserReportEntity.create(reporter.id(), reported.id(), reason, description));
        byte[] image = SampleImages.jpeg(600 + report.getId().intValue() % 100);
        reportFileService.save(report.getId(), List.of(new UserReportFileService.CheckedFile("대화 화면.jpg", "jpg", "image/jpeg", image)));
        memberAccountService.increaseReportCount(reported.id());
        friendService.separate(reporter.id(), reported.id());
        reportMessageService.saveRecent(report.getId(), reporter.id(), reported.id());
        jdbcTemplate.update("UPDATE tb_user_report SET created_at = ? WHERE report_id = ?", at, report.getId());
        return report;
    }

    /** 매니저가 검토하고 관리자가 확정한 신고와 그 제재 */
    private void sanction(Member reporter, Member reported, ReportReasonCode reason, int pointsBefore, SanctionTypeCode type, int days,
                          Long managerId, Long adminId, LocalDateTime at) {
        UserReportEntity report = report(reporter, reported, reason, "증거 화면을 첨부합니다.", at.minusHours(10));
        report.review(reason, reason.getPoints(), null, "증거로 위반을 확인했습니다.", managerId, at.minusHours(3));
        report.confirm(true, "검토 내용에 동의합니다.", adminId, at);
        LocalDateTime endsAt = days == 0 ? null : at.plusDays(days);
        UserSanctionEntity sanction = sanctionRepository.save(UserSanctionEntity.builder()
                .userId(reported.id()).reportId(report.getId()).violationCode(reason).points(reason.getPoints())
                .totalPoints(pointsBefore + reason.getPoints()).type(type).startedAt(at).endsAt(endsAt).build());
        notify(reported.id(), NotificationTypeCode.SANCTIONED, null, sanction.getId(), at);
        if (endsAt != null) {
            reported.user().suspendUntil(reason.getDesc(), at, endsAt);
        }
    }

    // ---------------------------------------------------------------- 문의와 메모

    private void createInquiries(List<Member> members, Long managerId, String guestPassword, LocalDateTime now) {
        String[][] inquiries = {
                {"ACCOUNT", "휴대폰 번호를 바꾸고 싶어요", "번호가 바뀌었는데 어디에서 수정하나요?"},
                {"MATCHING", "소개가 하루에 몇 명까지 나오나요?", "하루에 소개받는 인원이 궁금합니다."},
                {"ERROR", "사진이 올라가지 않아요", "프로필 사진을 바꾸려고 하면 멈춥니다."},
                {"REPORT", "신고 결과는 어떻게 확인하나요?", "지난주에 신고했는데 결과를 알고 싶어요."},
                {"OTHER", "제안이 있어요", "취미가 같은 사람을 먼저 보여 주면 좋겠어요."},
                {"MATCHING", "이용 서비스를 바꿀 수 있나요?", "소개팅에서 맞선으로 바꾸고 싶습니다."}};
        for (int n = 0; n < inquiries.length; n++) {
            Member member = members.get(n);
            LocalDateTime inquiredAt = now.minusHours(7 + n * 11L);
            if (inquiredAt.isBefore(member.joinedAt())) {
                inquiredAt = member.joinedAt().plusHours(1);
            }
            InquiryEntity inquiry = inquiryRepository.save(InquiryEntity.create(member.id(), InquiryCategoryCode.valueOf(inquiries[n][0]),
                    encryptionProvider.encrypt(inquiries[n][1]), encryptionProvider.encrypt(inquiries[n][2]), inquiredAt));
            if (n % 2 == 0) {
                LocalDateTime answeredAt = inquiredAt.plusHours(4);
                inquiry.answer(encryptionProvider.encrypt("안녕하세요. 문의해 주셔서 감사합니다. 앱의 내 정보 화면에서 확인하실 수 있습니다."), managerId, answeredAt);
                notify(member.id(), NotificationTypeCode.INQUIRY_ANSWERED, null, inquiry.getId(), answeredAt);
            }
        }
        for (int n = 0; n < GUEST_INQUIRY_NUMBERS.length; n++) {
            LocalDateTime inquiredAt = now.minusHours(6 + n * 30L);
            GuestInquiryEntity inquiry = guestInquiryRepository.save(GuestInquiryEntity.builder()
                    .inquiryNo(GUEST_INQUIRY_NUMBERS[n]).category(GuestInquiryCategoryCode.values()[n])
                    .name(encryptionProvider.encrypt("샘플 방문자")).email(encryptionProvider.encrypt("guest%d@example.com".formatted(n + 1)))
                    .title(encryptionProvider.encrypt("서비스가 궁금합니다")).content(encryptionProvider.encrypt("가입하려면 무엇이 필요한가요?"))
                    .password(guestPassword).inquiredAt(inquiredAt).build());
            if (n == 2) {
                inquiry.answer(encryptionProvider.encrypt("앱을 설치한 뒤 이메일로 가입하실 수 있습니다."), managerId, inquiredAt.plusHours(5));
            }
        }
    }

    private void createMemos(List<Member> members, Long managerId, LocalDateTime now) {
        memo(members.get(SANCTIONED_FROM + 1), "같은 사유로 두 번 제재받음. 다시 신고되면 바로 확인", managerId, now.minusDays(1));
        memo(members.get(SANCTIONED_FROM + 2), "영구 정지 검토 중", managerId, now.minusHours(12));
        memo(members.get(0), "전화로 번호 변경 방법을 안내함", managerId, now.minusHours(3));
    }

    private void memo(Member member, String content, Long operatorId, LocalDateTime at) {
        memoRepository.save(MemberMemoEntity.create(member.id(), encryptionProvider.encrypt(content), operatorId, at));
    }

    // ---------------------------------------------------------------- 공통

    private void notify(Long userId, NotificationTypeCode type, Long actorUserId, Long referenceId, LocalDateTime at) {
        notificationRepository.save(UserNotificationEntity.create(userId, type, actorUserId == null ? null : MemberModeCode.DATING, actorUserId, referenceId, at));
    }

    /** 저장이 취소되면 파일도 지운다 */
    private void saveFile(String key, byte[] content) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    fileStorage.delete(key);
                }
            }
        });
        fileStorage.save(key, content);
    }

    /** 가입 일시는 저장할 때 자동으로 들어가므로 저장한 뒤에 고친다 */
    private void backdate(Member member, LocalDateTime now) {
        LocalDateTime recent = now.minusHours(member.id() % 60);
        LocalDateTime lastLoginAt = recent.isBefore(member.joinedAt()) ? member.joinedAt() : recent;
        jdbcTemplate.update("UPDATE tb_user SET created_at = ?, last_login_at = ? WHERE user_id = ?", member.joinedAt(), lastLoginAt, member.id());
        // 프로필에 있는 계정 사본도 맞춘다. 정지·탈퇴 상태는 이벤트를 올리지 않고 바꿨으므로 여기서 함께 옮긴다
        jdbcTemplate.update("UPDATE tb_user_profile SET joined_at = ?, last_login_at = ?, account_status_code = ?, withdrawn_at = ? WHERE user_id = ?",
                member.joinedAt(), lastLoginAt, member.user().getStatus().getCode(), member.user().getWithdrawnAt(), member.id());
    }

    private LocalDate koreanDate(LocalDateTime at) {
        return at.atZone(clock.getZone()).withZoneSameInstant(DAY_ZONE).toLocalDate();
    }

    private static AccountInternalDto.ProfileSource profileSource(MemberAccountDto.Created source) {
        return new AccountInternalDto.ProfileSource(source.userId(), source.userUuid(), source.status(), source.createdAt(), source.lastLoginAt(),
                source.city(), source.cityHash(), source.district(), source.gender(), source.birthDate());
    }
}
