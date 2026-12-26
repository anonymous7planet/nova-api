package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ManualMatchingDto;
import com.nova.anonymousplanet.auth.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.auth.member.entity.ManualMatchingEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.auth.member.repository.ManualMatchingRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ManualMatchingService
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 관리자가 두 회원을 서로에게 소개하는 기능. 소개까지만 하고 친구 요청과 수락은 회원이 한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class ManualMatchingService {

    private final ManualMatchingRepository manualMatchingRepository;
    private final UserRecommendationRepository userRecommendationRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final RecommendationService recommendationService;
    private final NotificationService notificationService;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;

    /** 점수가 높은 회원부터. 최근에 로그인한 회원 500명 안에서 고른다 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<ManualMatchingDto.CandidateResponse> getCandidates(UserInfo operator, String userUuid, int page, int size) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity member = userProfileRepository.findByUserUuidAndUserRole(userUuid, UserRoleCode.USER).orElseThrow(UserNotFoundException::new);
        List<RecommendationService.Candidate> candidates = recommendable(member, null);

        PageRequest pageable = PageRequest.of(page, size);
        List<RecommendationService.Candidate> content = candidates.stream().skip(pageable.getOffset()).limit(size).toList();
        Set<Long> introduced = introducedWith(member.getId(), content.stream().map(RecommendationService.Candidate::userId).toList());
        return NovaPagingUtils.from(new PageImpl<>(content, pageable, candidates.size()), candidate -> toResponse(candidate, introduced));
    }

    /** 자동 소개와 같은 조건을 지키는 두 회원만 이어 준다. 한쪽에게 이미 소개됐으면 다른 쪽에만 소개한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 두 회원을 잠근 뒤에 방금 끝난 다른 소개·차단까지 보이게 한다
    public ManualMatchingDto.MatchingResponse create(UserInfo operator, ManualMatchingDto.CreateRequest request) {
        AdminPermissions.requireAdmin(operator); // 바로 알림이 가고 취소할 수 없다
        Long userId = findMember(request.userUuid()).getId();
        Long targetId = findMember(request.targetUserUuid()).getId();
        UserProfileEntity member = userProfileRepository.findAllForUpdate(List.of(userId, targetId)).stream()
                .filter(profile -> profile.getId().equals(userId)).findFirst().orElseThrow(UserNotFoundException::new);
        RecommendationService.Candidate target = recommendable(member, targetId).stream().findFirst()
                .orElseThrow(() -> new ConflictException(AuthErrorCode.MANUAL_MATCHING_NOT_ALLOWED));

        LocalDateTime now = LocalDateTime.now(clock);
        Set<Long> alreadyKnows = userRecommendationRepository.findBetween(userId, List.of(targetId)).stream()
                .map(UserRecommendationEntity::getUserId).collect(Collectors.toSet());
        ManualMatchingEntity matching = manualMatchingRepository.save(ManualMatchingEntity.create(userId, targetId, target.score().total(),
                encryptionProvider.encrypt(request.reason()), operator.userId(), now));
        introduce(userId, targetId, alreadyKnows, target, matching.getId());
        introduce(targetId, userId, alreadyKnows, target, matching.getId());

        AdminActivityContext.target(request.userUuid());
        AdminActivityContext.change("이어 준 회원", null, request.targetUserUuid());
        String loginId = userRepository.findById(operator.userId()).map(UserEntity::getLoginId).orElse(null);
        return toResponses(List.of(new ManualMatchingRepository.Row(matching, loginId))).get(matching.getId());
    }

    /** 최근 순 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<ManualMatchingDto.MatchingResponse> getMatchings(UserInfo operator, int page, int size) {
        AdminPermissions.requireAdmin(operator);
        var rows = manualMatchingRepository.findRows(PageRequest.of(page, size));
        Map<Long, ManualMatchingDto.MatchingResponse> responses = toResponses(rows.getContent());
        return NovaPagingUtils.from(rows, row -> responses.get(row.matching().getId()));
    }

    private UserEntity findMember(String uuid) {
        return userRepository.findByUuid(uuid).filter(user -> user.getRole() == UserRoleCode.USER).orElseThrow(UserNotFoundException::new);
    }

    private List<RecommendationService.Candidate> recommendable(UserProfileEntity member, Long targetId) {
        if (!recommendationService.isRecommendable(member)) {
            throw new ConflictException(AuthErrorCode.MANUAL_MATCHING_MEMBER_UNAVAILABLE);
        }
        return recommendationService.findManualCandidates(member, targetId);
    }

    private void introduce(Long userId, Long otherId, Set<Long> alreadyKnows, RecommendationService.Candidate target, Long matchingId) {
        if (alreadyKnows.contains(userId)) {
            return;
        }
        recommendationService.introduce(userId, otherId, target, matchingId);
        notificationService.notify(userId, NotificationTypeCode.NEW_RECOMMENDATION, MemberModeCode.DATING, otherId, null);
    }

    private Set<Long> introducedWith(Long userId, List<Long> targetIds) {
        return targetIds.isEmpty() ? Set.of() : userRecommendationRepository.findBetween(userId, targetIds).stream()
                .map(r -> r.getUserId().equals(userId) ? r.getTargetUserId() : r.getUserId()).collect(Collectors.toSet());
    }

    private ManualMatchingDto.CandidateResponse toResponse(RecommendationService.Candidate candidate, Set<Long> introduced) {
        MatchScore score = candidate.score();
        return new ManualMatchingDto.CandidateResponse(candidate.profile().getUser().getUuid(), candidate.profile().getNickname(),
                recommendationService.age(candidate.profile().getBirthDate()), candidate.city(),
                new ManualMatchingDto.ScoreResponse(score.total(), score.hobby(), score.age(), score.region(), score.lifestyle(),
                        score.survey().score(), score.survey().count()),
                introduced.contains(candidate.userId()));
    }

    private Map<Long, ManualMatchingDto.MatchingResponse> toResponses(List<ManualMatchingRepository.Row> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        List<ManualMatchingEntity> matchings = rows.stream().map(ManualMatchingRepository.Row::matching).toList();
        Set<Long> userIds = matchings.stream().flatMap(m -> Stream.of(m.getUser1Id(), m.getUser2Id())).collect(Collectors.toSet());
        Map<Long, ManualMatchingRepository.Member> members = manualMatchingRepository.findMembers(userIds).stream()
                .collect(Collectors.toMap(ManualMatchingRepository.Member::userId, Function.identity()));
        Map<Long, List<UserRecommendationEntity>> recommendations = manualMatchingRepository
                .findRecommendations(matchings.stream().map(ManualMatchingEntity::getId).toList()).stream()
                .collect(Collectors.groupingBy(UserRecommendationEntity::getManualMatchingId));
        List<FriendRequestEntity> requests = manualMatchingRepository.findRequests(userIds);
        return rows.stream().collect(Collectors.toMap(row -> row.matching().getId(), row -> {
            ManualMatchingEntity m = row.matching();
            List<UserRecommendationEntity> introduced = recommendations.getOrDefault(m.getId(), List.of());
            List<FriendRequestEntity> between = requests.stream()
                    .filter(f -> Set.of(f.getRequesterUserId(), f.getReceiverUserId()).equals(Set.of(m.getUser1Id(), m.getUser2Id()))).toList();
            return new ManualMatchingDto.MatchingResponse(m.getId(),
                    Stream.of(m.getUser1Id(), m.getUser2Id()).map(id -> toMember(members.get(id), introduced, between)).toList(),
                    m.getTotalScore(), m.getReason() == null ? null : encryptionProvider.decrypt(m.getReason()),
                    between.stream().anyMatch(f -> f.getAcceptedAt() != null), row.operatorLoginId(), m.getMatchedAt());
        }));
    }

    private static ManualMatchingDto.MemberResponse toMember(ManualMatchingRepository.Member member, List<UserRecommendationEntity> introduced,
                                                             List<FriendRequestEntity> requests) {
        List<UserRecommendationEntity> mine = introduced.stream().filter(r -> r.getUserId().equals(member.userId())).toList();
        return new ManualMatchingDto.MemberResponse(member.uuid(), member.nickname(), !mine.isEmpty(),
                mine.stream().anyMatch(r -> r.getViewedAt() != null),
                requests.stream().anyMatch(f -> f.getRequesterUserId().equals(member.userId())));
    }
}
