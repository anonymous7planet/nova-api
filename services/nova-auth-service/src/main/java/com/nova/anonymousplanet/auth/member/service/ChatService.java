package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.configuration.SignupAgeProperties;
import com.nova.anonymousplanet.auth.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ChatDto;
import com.nova.anonymousplanet.auth.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.auth.member.entity.ChatMessageEntity;
import com.nova.anonymousplanet.auth.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.ChatMessageRepository;
import com.nova.anonymousplanet.auth.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.auth.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ChatService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구끼리 하는 채팅. 채팅방은 친구가 될 때 FriendService 가 만들고, 차단·신고하면 닫는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final UserProfileRepository userProfileRepository;
    private final RecommendationService recommendationService;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;

    /** 최근에 대화한 순. 지금 볼 수 없는 회원(정지·탈퇴·차단·신고)의 채팅방은 뺀다 */
    @Transactional(readOnly = true)
    public List<ChatDto.RoomResponse> getRooms(Long userId) {
        List<ChatRoomEntity> rooms = chatRoomRepository.findOpen(userId);
        if (rooms.isEmpty()) {
            return List.of();
        }
        List<Long> partnerIds = rooms.stream().map(room -> room.partnerOf(userId)).toList();
        Map<Long, RecommendationDto.CardResponse> cards = recommendationService.getCards(userId, partnerIds);
        Set<Long> adults = findAdults(userId, partnerIds);
        List<ChatRoomEntity> visible = rooms.stream()
                .filter(room -> adults.contains(userId) && adults.contains(room.partnerOf(userId)) && cards.containsKey(room.partnerOf(userId))).toList();
        if (visible.isEmpty()) {
            return List.of();
        }
        Map<Long, ChatMessageEntity> lastMessages = chatMessageRepository.findAllById(visible.stream().map(ChatRoomEntity::getLastMessageId).toList())
                .stream().collect(Collectors.toMap(ChatMessageEntity::getId, Function.identity()));
        Map<Long, Long> unread = chatMessageRepository.countUnread(userId, visible.stream().map(ChatRoomEntity::getId).toList())
                .stream().collect(Collectors.toMap(ChatMessageRepository.Unread::roomId, ChatMessageRepository.Unread::count));
        Set<Long> friends = friendRequestRepository.findFriends(userId, FriendRequestStatusCode.ACCEPTED).stream()
                .map(f -> f.getRequesterUserId().equals(userId) ? f.getReceiverUserId() : f.getRequesterUserId()).collect(Collectors.toSet());

        return visible.stream().map(room -> {
            ChatMessageEntity last = lastMessages.get(room.getLastMessageId());
            return new ChatDto.RoomResponse(room.getId(), cards.get(room.partnerOf(userId)), last == null ? null : toResponse(userId, last),
                    room.getLastActiveAt(), unread.getOrDefault(room.getId(), 0L), friends.contains(room.partnerOf(userId)));
        }).toList();
    }

    /** 최근 대화, 지난 대화(before), 새 대화(after). 친구를 끊은 뒤에도 볼 수 있다 */
    @Transactional(readOnly = true)
    public ChatDto.MessagesResponse getMessages(Long userId, Long roomId, ChatDto.MessagesRequest request) {
        ChatRoomEntity room = requireVisible(userId, roomId, chatRoomRepository.findById(roomId).orElse(null));
        // 더 있는지 알 수 있게 하나 더 읽는다
        Limit limit = Limit.of(request.size() + 1);
        boolean newer = request.after() != null;
        List<ChatMessageEntity> found = newer
                ? chatMessageRepository.findByRoomIdAndIdGreaterThanOrderByIdAsc(roomId, request.after(), limit)
                : chatMessageRepository.findByRoomIdAndIdLessThanOrderByIdDesc(roomId, request.before() == null ? Long.MAX_VALUE : request.before(), limit);
        boolean hasMore = found.size() > request.size();
        List<ChatMessageEntity> page = hasMore ? found.subList(0, request.size()) : found;
        return new ChatDto.MessagesResponse((newer ? page : page.reversed()).stream().map(message -> toResponse(userId, message)).toList(),
                hasMore, room.readByPartnerOf(userId), isFriend(userId, room.partnerOf(userId)));
    }

    /** 채팅방을 잠가 대화 번호 순서와 저장되는 순서를 맞춘다. 어긋나면 새 대화 확인(after)이 대화를 빠뜨린다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatDto.MessageResponse send(Long userId, Long roomId, String content) {
        ChatRoomEntity room = requireVisible(userId, roomId, chatRoomRepository.findForUpdate(roomId).orElse(null));
        if (!isFriend(userId, room.partnerOf(userId))) {
            throw new ConflictException(AuthErrorCode.CHAT_NOT_FRIEND);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        ChatMessageEntity message = chatMessageRepository.save(ChatMessageEntity.create(roomId, userId, encryptionProvider.encrypt(content), now));
        room.sent(message.getId(), now);
        return new ChatDto.MessageResponse(message.getId(), true, content, now);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void read(Long userId, Long roomId, long messageId) {
        requireVisible(userId, roomId, chatRoomRepository.findForUpdate(roomId).orElse(null)).read(userId, messageId);
    }

    /** 남의 채팅방, 닫힌 채팅방, 볼 수 없는 상대의 채팅방은 없는 채팅방과 똑같이 404 다 */
    private ChatRoomEntity requireVisible(Long userId, Long roomId, ChatRoomEntity room) {
        if (room == null || !room.isOpenTo(userId) || !recommendationService.isVisible(userId, room.partnerOf(userId))
                || findAdults(userId, List.of(room.partnerOf(userId))).size() < 2) {
            throw notFound(roomId);
        }
        return room;
    }

    private boolean isFriend(Long userId, Long partnerId) {
        return friendRequestRepository.findBetween(userId, partnerId).stream().anyMatch(f -> f.getStatus() == FriendRequestStatusCode.ACCEPTED);
    }

    /** 나이 제한이 생기기 전에 가입한 만 19세 미만 회원은 친구여도 채팅할 수 없다 */
    private Set<Long> findAdults(Long userId, Collection<Long> partnerIds) {
        Set<Long> ids = new HashSet<>(partnerIds);
        ids.add(userId);
        LocalDate adultUntil = LocalDate.now(clock.withZone(DAY_ZONE)).minusYears(SignupAgeProperties.ADULT_AGE);
        return userProfileRepository.findAllById(ids).stream()
                .filter(profile -> profile.getBirthDate() != null && !profile.getBirthDate().isAfter(adultUntil))
                .map(UserProfileEntity::getId).collect(Collectors.toSet());
    }

    private ChatDto.MessageResponse toResponse(Long userId, ChatMessageEntity message) {
        return new ChatDto.MessageResponse(message.getId(), message.getSenderUserId().equals(userId),
                encryptionProvider.decrypt(message.getContent()), message.getSentAt());
    }

    private static NovaApplicationException notFound(Long roomId) {
        return new NotFoundException(AuthErrorCode.CHAT_ROOM_NOT_FOUND).messageArgs(roomId);
    }
}
