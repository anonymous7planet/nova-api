package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.sample.constant.AgeLimits;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.InvalidProfileImageException;
import com.nova.anonymousplanet.member.constant.ChatSignalTypeCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.dto.v1.ChatDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.ChatMessageEntity;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.image.ProfileImageProcessor;
import com.nova.anonymousplanet.member.repository.ChatMessageRepository;
import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.socket.ChatSignal;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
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
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;
    private final RecommendationService recommendationService;
    private final EncryptionProvider encryptionProvider;
    private final ProfileImageProcessor imageProcessor;
    private final FileStorage fileStorage;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    /** 이 모드의 채팅방. 최근에 대화한 순. 지금 볼 수 없는 회원(정지·탈퇴·차단·신고)의 채팅방은 뺀다 */
    @Transactional(readOnly = true)
    public List<ChatDto.RoomResponse> getRooms(Long userId, MemberModeCode mode) {
        List<ChatRoomEntity> rooms = chatRoomRepository.findOpen(mode, userId);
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
        Set<Long> friends = friendRequestRepository.findFriends(mode, userId, FriendRequestStatusCode.ACCEPTED).stream()
                .map(f -> f.getRequesterUserId().equals(userId) ? f.getReceiverUserId() : f.getRequesterUserId()).collect(Collectors.toSet());

        return visible.stream().map(room -> {
            ChatMessageEntity last = lastMessages.get(room.getLastMessageId());
            boolean friend = friends.contains(room.partnerOf(userId));
            boolean ending = friend && room.getMode() == MemberModeCode.DATING;
            return new ChatDto.RoomResponse(room.getId(), room.getMode(), cards.get(room.partnerOf(userId)), last == null ? null : toResponse(userId, last),
                    room.getLastActiveAt(), unread.getOrDefault(room.getId(), 0L), friend,
                    ending ? room.getEndsAt() : null, ending && room.isTurnOf(userId));
        }).toList();
    }

    /** 최근 대화, 지난 대화(before), 새 대화(after). 친구를 삭제한 뒤에도 볼 수 있다 */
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
        boolean friend = isFriend(userId, room);
        boolean ending = friend && room.getMode() == MemberModeCode.DATING;
        return new ChatDto.MessagesResponse((newer ? page : page.reversed()).stream().map(message -> toResponse(userId, message)).toList(),
                hasMore, room.readByPartnerOf(userId), friend, ending ? room.getEndsAt() : null, ending && room.isTurnOf(userId));
    }

    /** 채팅방을 잠가 대화 번호 순서와 저장되는 순서를 맞춘다. 어긋나면 새 대화 확인(after)이 대화를 빠뜨린다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatDto.MessageResponse send(Long userId, Long roomId, String content) {
        ChatRoomEntity room = lockForSending(userId, roomId);
        return save(room, ChatMessageEntity.text(roomId, userId, encryptionProvider.encrypt(content), LocalDateTime.now(clock)));
    }

    /** 사진 한 장이 대화 하나다. 저장이 취소되면 파일도 지운다 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ChatDto.MessageResponse sendImage(Long userId, Long roomId, MultipartFile file) {
        byte[] jpeg = compress(file); // 오래 걸리므로 채팅방을 잠그기 전에 한다
        ChatRoomEntity room = lockForSending(userId, roomId);
        String key = "chats/" + roomId + "/" + UUID.randomUUID() + ".jpg";
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteQuietly(key);
                }
            }
        });
        fileStorage.save(key, jpeg);
        return save(room, ChatMessageEntity.image(roomId, userId, key, LocalDateTime.now(clock)));
    }

    /** 대화의 사진 (JPEG). 이 채팅방의 사진이 아니면 404 */
    @Transactional(readOnly = true)
    public byte[] loadImage(Long userId, Long roomId, Long messageId) {
        requireVisible(userId, roomId, chatRoomRepository.findById(roomId).orElse(null));
        return chatMessageRepository.findById(messageId)
                .filter(message -> message.getRoomId().equals(roomId) && message.getImageKey() != null)
                .flatMap(message -> fileStorage.load(message.getImageKey()))
                .orElseThrow(() -> new NotFoundException(MemberErrorCode.CHAT_IMAGE_NOT_FOUND).messageArgs(messageId));
    }

    private ChatRoomEntity lockForSending(Long userId, Long roomId) {
        ChatRoomEntity room = requireVisible(userId, roomId, chatRoomRepository.findForUpdate(roomId).orElse(null));
        if (!isFriend(userId, room)) {
            throw new ConflictException(MemberErrorCode.CHAT_NOT_FRIEND);
        }
        return room;
    }

    private ChatDto.MessageResponse save(ChatRoomEntity room, ChatMessageEntity message) {
        ChatMessageEntity saved = chatMessageRepository.save(message);
        room.sent(saved.getId(), saved.getSentAt());
        room.spoke(saved.getSenderUserId(), saved.getSentAt());
        signal(ChatSignalTypeCode.NEW_MESSAGE, room);
        notificationService.notify(room.partnerOf(saved.getSenderUserId()), NotificationTypeCode.NEW_CHAT, room.getMode(), saved.getSenderUserId(), room.getId());
        return toResponse(saved.getSenderUserId(), saved);
    }

    private byte[] compress(MultipartFile file) {
        try {
            return imageProcessor.toJpeg(file == null ? null : file.getBytes());
        } catch (IOException e) {
            throw new InvalidProfileImageException();
        }
    }

    private void deleteQuietly(String key) {
        try {
            fileStorage.delete(key);
        } catch (RuntimeException e) {
            log.warn("채팅 사진 파일 삭제 실패 key={}", key, e);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void read(Long userId, Long roomId, long messageId) {
        ChatRoomEntity room = requireVisible(userId, roomId, chatRoomRepository.findForUpdate(roomId).orElse(null));
        notificationService.readChat(userId, roomId);
        if (room.read(userId, messageId)) {
            signal(ChatSignalTypeCode.READ, room);
        }
    }

    /** 두 회원의 연결된 기기에 알린다. 내 다른 기기의 화면도 맞춰야 하므로 나에게도 보낸다 */
    private void signal(ChatSignalTypeCode type, ChatRoomEntity room) {
        eventPublisher.publishEvent(new ChatSignal(type, room.getId(), List.of(room.getUser1Id(), room.getUser2Id())));
    }

    /** 남의 채팅방, 닫힌 채팅방, 볼 수 없는 상대의 채팅방은 없는 채팅방과 똑같이 404 다 */
    private ChatRoomEntity requireVisible(Long userId, Long roomId, ChatRoomEntity room) {
        if (room == null || !room.isOpenTo(userId) || !recommendationService.isVisible(userId, room.partnerOf(userId))
                || findAdults(userId, List.of(room.partnerOf(userId))).size() < 2) {
            throw notFound(roomId);
        }
        return room;
    }

    /** 채팅방의 모드에서 친구인지. 다른 모드의 친구는 이 방에서 보낼 수 없다 */
    private boolean isFriend(Long userId, ChatRoomEntity room) {
        return friendRequestRepository.findBetween(room.getMode(), userId, room.partnerOf(userId)).stream().anyMatch(f -> f.getStatus() == FriendRequestStatusCode.ACCEPTED);
    }

    /** 나이 제한이 생기기 전에 가입한 만 19세 미만 회원은 친구여도 채팅할 수 없다 */
    private Set<Long> findAdults(Long userId, Collection<Long> partnerIds) {
        Set<Long> ids = new HashSet<>(partnerIds);
        ids.add(userId);
        LocalDate adultUntil = LocalDate.now(clock.withZone(DAY_ZONE)).minusYears(AgeLimits.ADULT_AGE);
        return userProfileRepository.findAllById(ids).stream()
                .filter(profile -> profile.getBirthDate() != null && !profile.getBirthDate().isAfter(adultUntil))
                .map(UserProfileEntity::getId).collect(Collectors.toSet());
    }

    private ChatDto.MessageResponse toResponse(Long userId, ChatMessageEntity message) {
        return new ChatDto.MessageResponse(message.getId(), message.getSenderUserId().equals(userId),
                encryptionProvider.decrypt(message.getContent()),
                message.getImageKey() == null ? null : "/api/member/v1/chat-rooms/" + message.getRoomId() + "/messages/" + message.getId() + "/image",
                message.getSentAt());
    }

    private static NovaApplicationException notFound(Long roomId) {
        return new NotFoundException(MemberErrorCode.CHAT_ROOM_NOT_FOUND).messageArgs(roomId);
    }
}
