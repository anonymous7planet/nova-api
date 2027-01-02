package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.constant.LastActiveCode;
import com.nova.anonymousplanet.sample.region.Regions;
import com.nova.anonymousplanet.member.repository.UserSpecialtyRepository;
import com.nova.anonymousplanet.member.entity.UserSpecialtyEntity;
import com.nova.anonymousplanet.sample.constant.AgeLimits;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.member.entity.UserHobbyEntity;
import com.nova.anonymousplanet.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.repository.MatchingWeightRepository;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : RecommendationService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 소개. 그날 처음 부를 때 이성 3명을 뽑아 저장하고, 같은 날에는 같은 회원을 준다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendationService {

    static final int DAILY_COUNT = 3;
    /** 한 회원을 하루에 이만큼 소개했으면 다른 회원을 먼저 소개한다 (인기 있는 회원에게 쏠리지 않게) */
    static final int DAILY_EXPOSURE_LIMIT = 10;
    /** 점수를 계산할 회원 수. 최근에 로그인한 회원부터 */
    private static final int CANDIDATE_LIMIT = 500;
    /** 이상형을 정한 회원에게 무작위 한 명을 뽑을 범위. 조건에 많이 맞는 회원부터 이만큼 */
    static final int RANDOM_RANGE = 20;
    /** 답한 비율을 세는 기간과, 보여 주기 위한 최소 요청 수 */
    private static final int ANSWER_RATE_DAYS = 90;
    private static final int ANSWER_RATE_MIN_COUNT = 5;
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final UserRecommendationRepository recommendationRepository;
    private final UserProfileRepository userProfileRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final UserIdealRepository userIdealRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserSpecialtyRepository userSpecialtyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final UserProfileImageRepository userProfileImageRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final MatchingWeightRepository matchingWeightRepository;
    private final DatingItemService datingItemService;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;
    private final ChatRoomRepository chatRoomRepository;

    /** 오늘 소개된 회원. 자동 소개 3명 뒤에 관리자가 이어 준 회원이 붙는다. 소개할 회원이 모자라면 3명보다 적다. 소개한 뒤 정지·탈퇴했거나 차단·신고한 회원은 빠진다 */
    @Transactional
    public List<RecommendationDto.CardResponse> getToday(Long userId) {
        // 잠금을 가장 먼저 잡아야, 기다린 쪽이 앞에서 저장한 소개를 볼 수 있다
        UserProfileEntity me = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        List<UserRecommendationEntity> today = new ArrayList<>(recommendationRepository.findByUserIdAndRecommendedOnOrderBySortOrderAsc(userId, today()));
        if (today.stream().allMatch(UserRecommendationEntity::isManual)) { // 관리자가 이어 준 날에도 자동 소개는 그대로 나온다
            today.addAll(0, recommend(me));
        }
        return toCards(userId, today);
    }

    /** 나에게 소개됐거나, 소개팅/맞선에서 나에게 친구 요청을 보냈거나 친구인 회원의 프로필. 그 밖이거나 지금 볼 수 없는 회원이면 404 */
    @Transactional
    public RecommendationDto.ProfileResponse getProfile(Long userId, String targetUuid) {
        Long targetId = userProfileRepository.findIdByUserUuid(targetUuid).orElseThrow(UserNotFoundException::new);
        LocalDateTime now = LocalDateTime.now(clock);
        Optional<UserRecommendationEntity> recommendation = recommendationRepository.findByUserIdAndTargetUserId(userId, targetId);
        List<FriendRequestEntity> requests = friendRequestRepository.findBetween(MemberModeCode.DATING, userId, targetId);
        boolean connected = requests.stream()
                .anyMatch(r -> r.getStatus() == FriendRequestStatusCode.ACCEPTED || (r.getReceiverUserId().equals(userId) && r.isAnswerable(now)));
        if (recommendation.isEmpty() && !connected) {
            throw new UserNotFoundException();
        }
        RecommendationDto.CardResponse card = getCards(userId, List.of(targetId)).get(targetId);
        if (card == null) {
            throw new UserNotFoundException();
        }
        recommendation.ifPresent(r -> r.markViewed(now));
        ChatRoomEntity room = chatRoomRepository.findByUser1IdAndUser2Id(Math.min(userId, targetId), Math.max(userId, targetId)).stream()
                .filter(r -> r.getMode() == MemberModeCode.DATING).findFirst().orElse(null);
        boolean canRequest = !FriendRequestRules.isSent(userId, requests, room)
                && (room != null || recommendation.isPresent() || FriendRequestRules.awaited(requests, now).isPresent());

        UserProfileEntity target = userProfileRepository.findById(targetId).orElseThrow(UserNotFoundException::new);
        // 소득과 결혼·가족은 맞선 회원끼리만 본다. 소개된 뒤 한쪽이 소개팅으로 바꿨으면 보이지 않는다
        boolean bothMatch = target.getServiceMode() == ServiceModeCode.MATCH
                && userProfileRepository.findById(userId).filter(me -> me.getServiceMode() == ServiceModeCode.MATCH).isPresent();

        boolean schools = target.getSchoolPublic() == YesNoCode.YES;
        return new RecommendationDto.ProfileResponse(card,
                userProfileImageRepository.findByUserIdOrderBySortOrderAsc(targetId).stream().map(ProfileImageDto.ImageResponse::from).toList(),
                userHobbyRepository.findByUserIdOrderByIdAsc(targetId).stream().map(UserHobbyEntity::getHobby).toList(),
                userIntroductionRepository.findByUserIdOrderByIdAsc(targetId).stream()
                        .map(i -> new MemberProfileDto.IntroductionRequest(i.getTitle(), i.getContent())).toList(),
                target.getEducationLevel(), target.getReligion(), bothMatch ? RecommendationDto.MatchInfoResponse.from(target) : null,
                userSpecialtyRepository.findByUserIdOrderByIdAsc(targetId).stream().map(UserSpecialtyEntity::getSpecialty).toList(),
                target.getCompanyPublic() == YesNoCode.YES ? target.getCompanyName() : null,
                schools ? target.getKindergarten() : null, schools ? target.getElementarySchool() : null,
                schools ? target.getMiddleSchool() : null, schools ? target.getHighSchool() : null,
                schools ? target.getUniversity() : null, schools ? target.getGraduateSchool() : null,
                schools ? target.getMajor() : null, schools ? target.getGraduateMajor() : null,
                RecommendationDto.BasicInfoResponse.from(target), matchedConditions(userId, target),
                answerRate(friendRequestRepository.findByModeAndReceiverUserIdAndRequestedAtAfter(MemberModeCode.DATING, targetId, now.minusDays(ANSWER_RATE_DAYS)), now),
                target.getDatingApprovedAt() != null, canRequest);
    }

    /**
     * 같은 서비스(소개팅·맞선)를 쓰는 회원만 소개한다. 이상형의 나이는 꼭 지키고, 나머지 조건은 많이 맞는 회원을 먼저 소개한다. 맞는 수가 같으면 점수가 높은 회원으로 채우되,
     * 마지막 한 명은 점수와 상관없이 뽑는다. 점수가 낮은 회원의 반응도 있어야 나중에 학습할 수 있다
     */
    private List<UserRecommendationEntity> recommend(UserProfileEntity me) {
        if (!isMatchable(me)) {
            return List.of();
        }
        PreferenceDto.Preference wanted = userIdealRepository.findById(me.getId()).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE);
        List<UserProfileEntity> profiles = recommendationRepository.findCandidates(me.getId(), me.getServiceMode(), opposite(me.getGender()),
                UserStatusCode.NORMAL, bornAfter(wanted), bornUntil(wanted), Limit.of(CANDIDATE_LIMIT));
        // 드물게 조회 결과에 같은 회원이 두 번 들어와 소개 저장이 500 으로 실패했다. 한 번만 남긴다
        int found = profiles.size();
        profiles = profiles.stream().distinct().toList();
        if (profiles.size() < found) {
            log.warn("소개 후보 조회에 같은 회원이 겹쳐 나옴 userId={}, 조회={}, 실제={}", me.getId(), found, profiles.size());
        }
        if (profiles.isEmpty()) {
            return List.of();
        }
        MatchingWeightEntity weight = matchingWeightRepository.getCurrent();
        List<Candidate> candidates = score(me, wanted, profiles, weight);
        Collections.shuffle(candidates); // 점수가 같으면 무작위
        candidates.sort(Comparator.comparing(Candidate::crowded).thenComparing(c -> -c.matched()).thenComparing(c -> -c.score().total()));

        List<Candidate> picked = new ArrayList<>(candidates.subList(0, Math.min(DAILY_COUNT, candidates.size())));
        List<Candidate> rest = candidates.stream().skip(DAILY_COUNT - 1L).filter(c -> !c.crowded())
                .limit(PreferenceDto.Preference.NONE.equals(wanted) ? CANDIDATE_LIMIT : RANDOM_RANGE).toList();
        boolean random = candidates.size() > DAILY_COUNT && rest.size() > 1;
        if (random) {
            picked.set(DAILY_COUNT - 1, rest.get((int) (Math.random() * rest.size())));
        }
        List<UserRecommendationEntity> recommendations = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            recommendations.add(UserRecommendationEntity.create(me.getId(), picked.get(i).userId(), today(), i + 1,
                    picked.get(i).score(), weight.getId(), random && i == DAILY_COUNT - 1).inService(me.getServiceMode()));
        }
        return recommendationRepository.saveAll(recommendations);
    }

    /** 지금 다른 회원에게 소개할 수 있는 회원인지. 정지·탈퇴·승인 대기, 만 19세 미만, 성별이 기타인 회원, 소개팅/맞선을 끈 회원, 필수 항목이 모자란 회원은 안 된다 */
    public boolean isRecommendable(UserProfileEntity member) {
        return member.getAccountStatus() == UserStatusCode.NORMAL && isMatchable(member);
    }

    /** 관리자가 me 와 이어 줄 수 있는 회원. 이상형의 나이는 두 회원 모두 지킨다. 점수가 높은 회원부터. targetId 를 주면 그 회원만 확인한다 */
    @Transactional(readOnly = true)
    public List<Candidate> findManualCandidates(UserProfileEntity me, Long targetId) {
        PreferenceDto.Preference wanted = userIdealRepository.findById(me.getId()).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE);
        List<UserProfileEntity> profiles = recommendationRepository.findManualCandidates(me.getId(), me.getServiceMode(), opposite(me.getGender()),
                UserStatusCode.NORMAL, bornAfter(wanted), bornUntil(wanted), targetId, Limit.of(CANDIDATE_LIMIT)).stream().distinct().toList();
        Map<Long, PreferenceDto.Preference> theirs = userIdealRepository.findAllById(profiles.stream().map(UserProfileEntity::getId).toList()).stream()
                .collect(Collectors.toMap(UserIdealEntity::getUserId, UserIdealEntity::getPreference));
        int myAge = age(me.getBirthDate());
        List<UserProfileEntity> mutual = profiles.stream().filter(p -> isWantedAge(theirs.get(p.getId()), myAge)).toList();
        if (mutual.isEmpty()) {
            return List.of();
        }
        List<Candidate> candidates = score(me, wanted, mutual, matchingWeightRepository.getCurrent());
        candidates.sort(Comparator.comparing((Candidate c) -> -c.score().total()).thenComparing(c -> -c.userId())); // 페이지를 넘겨도 순서가 같아야 한다
        return candidates;
    }

    /** 관리자가 이어 준 회원을 오늘 소개의 맨 뒤에 넣는다 */
    @Transactional
    public void introduce(Long userId, Long targetId, Candidate candidate, Long manualMatchingId) {
        long manual = recommendationRepository.findByUserIdAndRecommendedOnOrderBySortOrderAsc(userId, today()).stream()
                .filter(UserRecommendationEntity::isManual).count();
        recommendationRepository.save(UserRecommendationEntity.createManual(userId, targetId, today(), DAILY_COUNT + (int) manual + 1,
                candidate.score(), candidate.weightId(), manualMatchingId)
                .inService(userProfileRepository.findById(userId).map(UserProfileEntity::getServiceMode).orElse(null)));
    }

    private List<Candidate> score(UserProfileEntity me, PreferenceDto.Preference wanted, List<UserProfileEntity> profiles, MatchingWeightEntity weight) {
        Set<Long> ids = profiles.stream().map(UserProfileEntity::getId).collect(Collectors.toCollection(HashSet::new));
        ids.add(me.getId());
        Map<Long, Set<HobbyCode>> hobbies = hobbiesOf(ids);
        Set<Long> crowded = Set.copyOf(recommendationRepository.findTargetsShownAtLeast(today(), DAILY_EXPOSURE_LIMIT));
        Map<Long, SurveyMatch> surveys = surveysWith(me.getId(), profiles);
        Set<HobbyCode> myHobbies = hobbies.getOrDefault(me.getId(), Set.of());
        MatchScore.Region myRegion = regionOf(me);
        return profiles.stream()
                .map(p -> {
                    MatchScore.Region region = regionOf(p);
                    Set<HobbyCode> theirs = hobbies.getOrDefault(p.getId(), Set.of());
                    return new Candidate(p, region.city(), crowded.contains(p.getId()), PreferenceMatch.count(me.getServiceMode(), wanted, p, theirs, region.city()),
                            MatchScore.of(me, myHobbies, myRegion, p, theirs, region, surveys.getOrDefault(p.getId(), SurveyMatch.NONE), weight), weight.getId());
                })
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** 소개팅/맞선을 켜고 필수 항목을 다 채운 회원만. 나이 제한이 생기기 전에 가입한 만 19세 미만 회원은 누구와도 소개하지 않는다 */
    private boolean isMatchable(UserProfileEntity member) {
        return member.isDatingEnabled() && opposite(member.getGender()) != null && member.getBirthDate() != null && !member.getBirthDate().isAfter(adultUntil())
                && datingItemService.findMissing(member, member.getServiceMode()).isEmpty();
    }

    private LocalDate adultUntil() {
        return today().minusYears(AgeLimits.ADULT_AGE);
    }

    private LocalDate bornAfter(PreferenceDto.Preference wanted) {
        return wanted.maxAge() == null ? null : today().minusYears(wanted.maxAge() + 1L);
    }

    private LocalDate bornUntil(PreferenceDto.Preference wanted) {
        return wanted.minAge() == null ? adultUntil() : today().minusYears(wanted.minAge());
    }

    private static boolean isWantedAge(PreferenceDto.Preference wanted, int age) {
        return wanted == null || ((wanted.minAge() == null || age >= wanted.minAge()) && (wanted.maxAge() == null || age <= wanted.maxAge()));
    }

    private Integer matchedConditions(Long userId, UserProfileEntity target) {
        PreferenceDto.Preference wanted = userIdealRepository.findById(userId).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE);
        if (PreferenceDto.Preference.NONE.equals(wanted)) {
            return null;
        }
        ServiceModeCode mode = userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new).getServiceMode();
        return PreferenceMatch.count(mode, wanted, target, hobbiesOf(List.of(target.getId())).getOrDefault(target.getId(), Set.of()), regionOf(target).city());
    }

    /** 받은 요청 중 수락이나 거절로 답한 비율. 아직 답할 수 있는 요청과, 답하기 전에 취소·차단된 요청은 세지 않는다 */
    static Integer answerRate(List<FriendRequestEntity> received, LocalDateTime now) {
        long answered = received.stream().filter(r -> r.getAcceptedAt() != null || r.getRejectedAt() != null).count();
        long expired = received.stream().filter(r -> r.getStatus() == FriendRequestStatusCode.PENDING && !r.isAnswerable(now)).count();
        long total = answered + expired;
        return total < ANSWER_RATE_MIN_COUNT ? null : (int) Math.round(answered * 100.0 / total);
    }

    private List<RecommendationDto.CardResponse> toCards(Long userId, List<UserRecommendationEntity> recommendations) {
        Map<Long, RecommendationDto.CardResponse> cards = getCards(userId, recommendations.stream().map(UserRecommendationEntity::getTargetUserId).toList());
        return recommendations.stream().map(r -> cards.get(r.getTargetUserId())).filter(Objects::nonNull).toList();
    }

    /** 지금 볼 수 있는 회원의 카드. 정지·탈퇴했거나 차단·신고한 사이는 빠진다 */
    @Transactional(readOnly = true)
    public Map<Long, RecommendationDto.CardResponse> getCards(Long userId, Collection<Long> targetIds) {
        if (targetIds.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = new HashSet<>(targetIds);
        List<UserProfileEntity> targets = recommendationRepository.findVisible(userId, ids, UserStatusCode.NORMAL);
        Map<Long, Integer> scores = recommendationRepository.findBetween(userId, ids).stream().collect(Collectors.toMap(
                r -> r.getUserId().equals(userId) ? r.getTargetUserId() : r.getUserId(), UserRecommendationEntity::getTotalScore, (a, b) -> a));
        Map<Long, ProfileImageDto.ImageResponse> images = userProfileImageRepository.findByUserIdInAndIsMain(ids, YesNoCode.YES).stream()
                .collect(Collectors.toMap((UserProfileImageEntity image) -> image.getUserId(), ProfileImageDto.ImageResponse::from, (a, b) -> a));
        ids.add(userId);
        Map<Long, Set<HobbyCode>> hobbies = hobbiesOf(ids);
        Set<HobbyCode> mine = hobbies.getOrDefault(userId, Set.of());
        Map<Long, SurveyMatch> surveys = surveysWith(userId, targets);
        return targets.stream().collect(Collectors.toMap(UserProfileEntity::getId, target ->
                new RecommendationDto.CardResponse(target.getUserUuid(), target.getNickname(), age(target.getBirthDate()),
                        regionOf(target).city(),
                        images.get(target.getId()),
                        hobbies.getOrDefault(target.getId(), Set.of()).stream().filter(mine::contains).sorted().toList(),
                        scores.get(target.getId()), surveys.getOrDefault(target.getId(), SurveyMatch.NONE).similar(),
                        lastActive(target.getLastLoginAt()))));
    }

    /** 정지·탈퇴하지 않았고 차단·신고한 사이도 아닌지 */
    @Transactional(readOnly = true)
    public boolean isVisible(Long userId, Long targetId) {
        return !recommendationRepository.findVisible(userId, List.of(targetId), UserStatusCode.NORMAL).isEmpty();
    }

    /** 나와 함께 답한 설문 문항이 있는 회원만 들어 있다. 설문은 맞선에서만 쓴다 */
    private Map<Long, SurveyMatch> surveysWith(Long userId, List<UserProfileEntity> targets) {
        List<Long> ids = targets.stream().filter(target -> target.getServiceMode() == ServiceModeCode.MATCH).map(UserProfileEntity::getId).toList();
        List<SurveyAnswerRepository.Row> mine = ids.isEmpty() ? List.of() : surveyAnswerRepository.findAllMine(userId);
        if (mine.isEmpty()) {
            return Map.of();
        }
        Map<Long, Map<Long, Integer>> theirs = surveyAnswerRepository.findShared(userId, ids).stream().collect(Collectors.groupingBy(
                SurveyAnswerRepository.Choice::userId,
                Collectors.toMap(SurveyAnswerRepository.Choice::questionId, SurveyAnswerRepository.Choice::choiceNo)));
        return theirs.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> SurveyMatch.of(mine, entry.getValue())));
    }

    private Map<Long, Set<HobbyCode>> hobbiesOf(Collection<Long> userIds) {
        return userHobbyRepository.findByUserIdIn(userIds).stream().collect(Collectors.groupingBy(
                hobby -> hobby.getUserId(), Collectors.mapping(UserHobbyEntity::getHobby, Collectors.toSet())));
    }

    private MatchScore.Region regionOf(UserProfileEntity profile) {
        return new MatchScore.Region(Regions.city(encryptionProvider.decrypt(profile.getCity())), encryptionProvider.decrypt(profile.getDistrict()));
    }

    /** 한국 날짜로 센 만 나이 */
    public Integer age(LocalDate birthDate) {
        return birthDate == null ? null : Period.between(birthDate, today()).getYears();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DAY_ZONE));
    }

    private LastActiveCode lastActive(LocalDateTime lastLoginAt) {
        return LastActiveCode.of(lastLoginAt == null ? null : lastLoginAt.atZone(clock.getZone()).withZoneSameInstant(DAY_ZONE).toLocalDate(), today());
    }

    /** 이성만 소개한다. 성별이 기타이거나 없으면 소개하지 않는다 */
    private static GenderCode opposite(GenderCode gender) {
        if (gender == GenderCode.MALE) {
            return GenderCode.FEMALE;
        }
        return gender == GenderCode.FEMALE ? GenderCode.MALE : null;
    }

    public record Candidate(UserProfileEntity profile, String city, boolean crowded, int matched, MatchScore score, Long weightId) {

        public Long userId() {
            return profile.getId();
        }
    }
}
