package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.constant.ReportSourceCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.FriendRequestDirectionCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.dto.v1.FriendDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : FriendService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청·수락·거절·취소와 친구 목록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class FriendService {

    /** 보낸 요청은 최근 것부터 이만큼만 보여 준다 */
    private static final int SENT_LIMIT = 100;

    private final FriendRequestRepository friendRequestRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final UserRecommendationRepository userRecommendationRepository;
    private final UserProfileRepository userProfileRepository;
    private final RecommendationService recommendationService;
    private final NotificationService notificationService;
    private final Clock clock;

    /**
     * 친구 요청. 모드마다 따로 맺는다.
     * 1. 상대가 보낸 요청이 있으면 바로 친구가 된다
     * 2. 없으면 나에게 소개된 회원에게만, 한 사람에게 한 번만 보낼 수 있다. 친구찾기는 같은 모임의 확정자끼리만인데 아직 모임이 없어 보낼 수 없다
     * 3. 친구였다가 삭제했으면 두 회원 모두 다시 한 번 보낼 수 있다. 차단·신고로 끝난 사이는 차단을 풀어도 보낼 수 없다
     */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 두 회원을 잠근 뒤에 방금 끝난 다른 변경까지 보이게 한다
    public FriendDto.CreateResponse request(Long userId, MemberModeCode mode, String targetUuid) {
        Long targetId = findMember(targetUuid);
        lock(userId, targetId);
        requireVisible(userId, targetId);

        LocalDateTime now = LocalDateTime.now(clock);
        List<FriendRequestEntity> requests = friendRequestRepository.findBetween(mode, userId, targetId);
        FriendRequestEntity mine = requests.stream().filter(r -> r.getRequesterUserId().equals(userId)).findFirst().orElse(null);
        // 채팅방은 친구가 될 때 생기므로, 있으면 친구였던 사이다. 차단·신고하면 닫힌다
        ChatRoomEntity room = findRoom(mode, userId, targetId);
        if (FriendRequestRules.isSent(userId, requests, room)) {
            throw new ConflictException(MemberErrorCode.FRIEND_REQUEST_ALREADY_SENT);
        }
        FriendRequestEntity theirs = FriendRequestRules.awaited(requests, now).orElse(null);
        if (theirs != null) {
            becomeFriends(theirs, now);
            return new FriendDto.CreateResponse(theirs.getId(), theirs.getStatus());
        }
        if (room == null && (mode != MemberModeCode.DATING || userRecommendationRepository.findByUserIdAndTargetUserId(userId, targetId).isEmpty())) {
            throw new UserNotFoundException();
        }
        FriendRequestEntity request = mine;
        if (request == null) {
            request = friendRequestRepository.save(FriendRequestEntity.create(mode, userId, targetId, now).inService(mode != MemberModeCode.DATING ? null
                    : userProfileRepository.findById(userId).map(UserProfileEntity::getServiceMode).orElse(null)));
        } else {
            request.requestAgain(now);
        }
        notificationService.notify(targetId, NotificationTypeCode.FRIEND_REQUEST_RECEIVED, mode, userId, request.getId());
        return new FriendDto.CreateResponse(request.getId(), request.getStatus());
    }

    /** 지금 볼 수 없는 회원(정지·탈퇴·차단·신고)의 요청은 빼고 준다 */
    @Transactional(readOnly = true)
    public List<FriendDto.RequestResponse> getRequests(Long userId, MemberModeCode mode, FriendRequestDirectionCode direction) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (direction == FriendRequestDirectionCode.SENT) {
            return toResponses(userId, friendRequestRepository.findByModeAndRequesterUserIdAndCancelledAtIsNullOrderByRequestedAtDescIdDesc(mode, userId, Limit.of(SENT_LIMIT)),
                    FriendRequestEntity::getReceiverUserId,
                    (request, member) -> toResponse(request, member, request.statusForRequester(now)));
        }
        return toResponses(userId, friendRequestRepository.findByModeAndReceiverUserIdAndStatusAndRequestedAtAfterOrderByRequestedAtDescIdDesc(
                        mode, userId, FriendRequestStatusCode.PENDING, now.minusDays(FriendRequestEntity.VALID_DAYS)),
                FriendRequestEntity::getRequesterUserId,
                (request, member) -> toResponse(request, member, request.getStatus()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void accept(Long userId, Long requestId) {
        FriendRequestEntity request = findReceived(userId, requestId);
        requireVisible(userId, request.getRequesterUserId());
        becomeFriends(request, LocalDateTime.now(clock));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(Long userId, Long requestId) {
        findReceived(userId, requestId).reject(LocalDateTime.now(clock));
    }

    /** 이미 거절된 요청이어도 거절된 것이 드러나지 않게 똑같이 취소된다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(Long userId, Long requestId) {
        FriendRequestEntity request = lockRequest(requestId, FriendRequestRepository.Users::requesterUserId, userId);
        LocalDateTime now = LocalDateTime.now(clock);
        if (!request.isAwaited(now)) {
            throw new ConflictException(MemberErrorCode.FRIEND_REQUEST_CLOSED);
        }
        request.cancel(now);
        notificationService.withdraw(request.getReceiverUserId(), NotificationTypeCode.FRIEND_REQUEST_RECEIVED, requestId);
    }

    @Transactional(readOnly = true)
    public List<FriendDto.FriendResponse> getFriends(Long userId, MemberModeCode mode) {
        return toResponses(userId, friendRequestRepository.findFriends(mode, userId, FriendRequestStatusCode.ACCEPTED),
                request -> request.getRequesterUserId().equals(userId) ? request.getReceiverUserId() : request.getRequesterUserId(),
                (request, member) -> new FriendDto.FriendResponse(request.getMode(), member, request.getAcceptedAt()));
    }

    /** 이 모드의 친구만 삭제한다. 채팅방은 닫지 않아 다시 친구가 되면 이어서 쓴다. 친구가 아니면 아무것도 바꾸지 않는다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void unfriend(Long userId, MemberModeCode mode, String targetUuid) {
        end(List.of(mode), userId, findMember(targetUuid), List.of(FriendRequestStatusCode.ACCEPTED));
    }

    /** 말이 없어 끝낼 때. 친구 삭제와 같아 다시 요청할 수 있다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void endSilentDating(Long userId, Long otherUserId) {
        end(List.of(MemberModeCode.DATING), userId, otherUserId, List.of(FriendRequestStatusCode.ACCEPTED));
    }

    /** 신고가 생긴 곳. 소개팅/맞선에서 이어진 적이 있으면 신고한 회원의 이용 서비스, 아니면 친구찾기 */
    @Transactional(readOnly = true)
    public ReportSourceCode sourceBetween(Long reporterId, Long reportedId) {
        boolean dating = findRoom(MemberModeCode.DATING, reporterId, reportedId) != null
                || !friendRequestRepository.findBetween(MemberModeCode.DATING, reporterId, reportedId).isEmpty()
                || userRecommendationRepository.findByUserIdAndTargetUserId(reporterId, reportedId).isPresent();
        if (!dating) {
            return ReportSourceCode.FRIEND;
        }
        return userProfileRepository.findById(reporterId).map(UserProfileEntity::getServiceMode).orElse(null) == ServiceModeCode.MATCH
                ? ReportSourceCode.MATCH : ReportSourceCode.DATE;
    }

    /** 차단하거나 신고했을 때. 두 모드 모두에서 대기 중인 요청과 친구 관계를 모두 끝내고, 채팅방을 닫고, 서로의 알림을 지운다. 차단을 풀어도 다시 열리지 않는다 */
    @Transactional
    public void separate(Long userId, Long otherUserId) {
        end(List.of(MemberModeCode.values()), userId, otherUserId, List.of(FriendRequestStatusCode.PENDING, FriendRequestStatusCode.ACCEPTED));
        findRooms(userId, otherUserId).forEach(room -> room.close(LocalDateTime.now(clock)));
        notificationService.separate(userId, otherUserId);
    }

    /** 친구가 되면 그 모드의 채팅방이 생기고(예전 방이 있으면 이어서 쓴다), 요청을 보낸 회원에게 알린다 */
    private void becomeFriends(FriendRequestEntity request, LocalDateTime now) {
        request.accept(now);
        ChatRoomEntity room = findRoom(request.getMode(), request.getRequesterUserId(), request.getReceiverUserId());
        if (room == null) {
            room = chatRoomRepository.save(ChatRoomEntity.open(request.getMode(), request.getRequesterUserId(), request.getReceiverUserId(), now));
        } else {
            room.restartSilence(now);
        }
        notificationService.notify(request.getRequesterUserId(), NotificationTypeCode.FRIEND_ACCEPTED, request.getMode(), request.getReceiverUserId(), room.getId());
    }

    /** 이 모드의 채팅방. 친구였던 적이 없으면 null */
    private ChatRoomEntity findRoom(MemberModeCode mode, Long userId, Long otherUserId) {
        return findRooms(userId, otherUserId).stream().filter(room -> room.getMode() == mode).findFirst().orElse(null);
    }

    private List<ChatRoomEntity> findRooms(Long userId, Long otherUserId) {
        return chatRoomRepository.findByUser1IdAndUser2Id(Math.min(userId, otherUserId), Math.max(userId, otherUserId));
    }

    private void end(List<MemberModeCode> modes, Long userId, Long otherUserId, List<FriendRequestStatusCode> statuses) {
        lock(userId, otherUserId);
        friendRequestRepository.end(modes, userId, otherUserId, statuses, LocalDateTime.now(clock));
    }

    private FriendRequestEntity findReceived(Long userId, Long requestId) {
        FriendRequestEntity request = lockRequest(requestId, FriendRequestRepository.Users::receiverUserId, userId);
        if (!request.isAnswerable(LocalDateTime.now(clock))) {
            throw new ConflictException(MemberErrorCode.FRIEND_REQUEST_CLOSED);
        }
        return request;
    }

    /** 내 것이 아닌 요청은 없는 요청과 똑같이 404 다. 잠근 뒤에 읽어야 방금 바뀐 상태가 보인다 */
    private FriendRequestEntity lockRequest(Long requestId, Function<FriendRequestRepository.Users, Long> owner, Long userId) {
        FriendRequestRepository.Users users = friendRequestRepository.findUsers(requestId)
                .filter(found -> owner.apply(found).equals(userId)).orElseThrow(() -> notFound(requestId));
        lock(users.requesterUserId(), users.receiverUserId());
        return friendRequestRepository.findById(requestId).orElseThrow(() -> notFound(requestId));
    }

    /** 두 회원 사이의 처리를 한 번에 하나씩 하게 한다. 항상 번호 순서로 잠가 서로 기다리다 멈추는 일이 없다 */
    private void lock(Long userId, Long otherUserId) {
        userProfileRepository.findAllForUpdate(List.of(userId, otherUserId));
    }

    /** 정지·탈퇴했거나 차단·신고한 사이면 없는 회원으로 본다 */
    private void requireVisible(Long userId, Long targetId) {
        if (!recommendationService.isVisible(userId, targetId)) {
            throw new UserNotFoundException();
        }
    }

    private <T> List<T> toResponses(Long userId, List<FriendRequestEntity> requests, Function<FriendRequestEntity, Long> other,
                                    BiFunction<FriendRequestEntity, RecommendationDto.CardResponse, T> mapper) {
        Map<Long, RecommendationDto.CardResponse> cards = recommendationService.getCards(userId, requests.stream().map(other).toList());
        return requests.stream().filter(r -> cards.containsKey(other.apply(r))).map(r -> mapper.apply(r, cards.get(other.apply(r)))).toList();
    }

    private static FriendDto.RequestResponse toResponse(FriendRequestEntity request, RecommendationDto.CardResponse member, FriendRequestStatusCode status) {
        return new FriendDto.RequestResponse(request.getId(), request.getMode(), member, status, request.getRequestedAt(), request.getExpiresAt());
    }

    private Long findMember(String userUuid) {
        return userProfileRepository.findIdByUserUuid(userUuid).orElseThrow(UserNotFoundException::new);
    }

    private static NovaApplicationException notFound(Long requestId) {
        return new NotFoundException(MemberErrorCode.FRIEND_REQUEST_NOT_FOUND).messageArgs(requestId);
    }
}
