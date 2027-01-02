package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ChatSignalTypeCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.socket.ChatSignal;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.dto.v1.ChatDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.ChatMessageEntity;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.image.ProfileImageProcessor;
import com.nova.anonymousplanet.member.image.TestImages;
import com.nova.anonymousplanet.member.repository.ChatMessageRepository;
import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Limit;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ChatServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅 규칙 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class ChatServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);
    private static final long ROOM = 10L;

    private final ChatRoomRepository rooms = mock(ChatRoomRepository.class);
    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final FriendRequestRepository requests = mock(FriendRequestRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final RecommendationService recommendationService = mock(RecommendationService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ChatService service = new ChatService(rooms, messages, requests, profiles, mock(NotificationService.class), recommendationService, encryption,
            new ProfileImageProcessor(1280, 0.8f), storage,
            Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC), events);

    private ChatRoomEntity room;
    private FriendRequestEntity friend;

    @BeforeEach
    void setUp() {
        room = ChatRoomEntity.open(MemberModeCode.DATING, 2L, 1L, NOW.minusDays(1));
        ReflectionTestUtils.setField(room, "id", ROOM);
        when(rooms.findById(ROOM)).thenReturn(Optional.of(room));
        when(rooms.findForUpdate(ROOM)).thenReturn(Optional.of(room));
        when(rooms.findOpen(MemberModeCode.DATING, 1L)).thenReturn(List.of(room));
        friend = FriendRequestEntity.create(MemberModeCode.DATING, 2L, 1L, NOW.minusDays(1));
        friend.accept(NOW.minusDays(1));
        when(requests.findBetween(eq(MemberModeCode.DATING), anyLong(), anyLong())).thenReturn(List.of(friend));
        when(recommendationService.isVisible(anyLong(), anyLong())).thenReturn(true);
        birthDates(LocalDate.of(1995, 1, 1), LocalDate.of(1995, 1, 1));
        when(encryption.encrypt(anyString())).thenAnswer(call -> "enc:" + call.<String>getArgument(0));
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.<String>getArgument(0).substring(4));
        when(messages.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 100L);
            return call.getArgument(0);
        });
    }

    private void birthDates(LocalDate mine, LocalDate partners) {
        UserProfileEntity me = profile(1L, mine);
        UserProfileEntity partner = profile(2L, partners);
        when(profiles.findAllById(any())).thenReturn(List.of(me, partner));
    }

    private static UserProfileEntity profile(long id, LocalDate birthDate) {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(id);
        when(profile.getBirthDate()).thenReturn(birthDate);
        return profile;
    }

    private static List<ChatMessageEntity> messages(long... ids) {
        return LongStream.of(ids).mapToObj(id -> {
            ChatMessageEntity message = ChatMessageEntity.text(ROOM, id % 2 == 0 ? 2L : 1L, "enc:글" + id, NOW);
            ReflectionTestUtils.setField(message, "id", id);
            return message;
        }).toList();
    }

    private static void assertError(ThrowingCallable call, MemberErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private void assertHidden(Long userId) {
        assertError(() -> service.getMessages(userId, ROOM, new ChatDto.MessagesRequest(null, null, null)), MemberErrorCode.CHAT_ROOM_NOT_FOUND);
        assertError(() -> service.send(userId, ROOM, "글"), MemberErrorCode.CHAT_ROOM_NOT_FOUND);
        assertError(() -> service.read(userId, ROOM, 1), MemberErrorCode.CHAT_ROOM_NOT_FOUND);
        verify(messages, never()).save(any());
    }

    @Test
    @DisplayName("보내면 암호화한 값만 저장하고, 원래 글자로 돌려주며, 채팅방의 마지막 대화가 바뀐다")
    void send() {
        assertThat(service.send(1L, ROOM, "안녕 <b>")).isEqualTo(new ChatDto.MessageResponse(100L, true, "안녕 <b>", null, NOW));
        verify(encryption).encrypt("안녕 <b>");
        assertThat(room.getLastMessageId()).isEqualTo(100);
        assertThat(room.getLastActiveAt()).isEqualTo(NOW);
        assertThat(service.send(1L, ROOM, "비밀").toString()).as("로그에 내용이 남지 않는다").doesNotContain("비밀");
    }

    @Test
    @DisplayName("사진은 JPEG 로 바꿔 저장하고 주소로 돌려주며, 저장이 취소되면 파일을 지운다. 사진이 아니면 400")
    void sendImage() throws Exception {
        TransactionSynchronizationManager.initSynchronization();
        try {
            ChatDto.MessageResponse sent = service.sendImage(1L, ROOM, new MockMultipartFile("file", TestImages.png(20, 10)));
            assertThat(sent).isEqualTo(new ChatDto.MessageResponse(100L, true, null, "/api/member/v1/chat-rooms/10/messages/100/image", NOW));
            assertThat(room.getLastMessageId()).isEqualTo(100);
            ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<byte[]> jpeg = ArgumentCaptor.forClass(byte[].class);
            verify(storage).save(key.capture(), jpeg.capture());
            assertThat(key.getValue()).matches("chats/10/[0-9a-f-]{36}\\.jpg");
            assertThat(jpeg.getValue()).startsWith(0xFF, 0xD8, 0xFF);
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
            verify(storage, never()).delete(any());
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            verify(storage).delete(key.getValue());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertError(() -> service.sendImage(1L, ROOM, new MockMultipartFile("file", "<html>".getBytes())), MemberErrorCode.PROFILE_IMAGE_INVALID);
        assertError(() -> service.sendImage(1L, ROOM, null), MemberErrorCode.PROFILE_IMAGE_INVALID);
    }

    @Test
    @DisplayName("사진은 그 채팅방의 사진 대화만 볼 수 있다")
    void loadImage() {
        when(messages.findById(5L)).thenReturn(Optional.of(ChatMessageEntity.image(ROOM, 2L, "chats/10/a.jpg", NOW)));
        when(messages.findById(6L)).thenReturn(Optional.of(ChatMessageEntity.image(99L, 2L, "chats/99/b.jpg", NOW)));
        when(messages.findById(7L)).thenReturn(Optional.of(ChatMessageEntity.text(ROOM, 2L, "enc:글", NOW)));
        when(storage.load(anyString())).thenReturn(Optional.of(new byte[]{1}));
        assertThat(service.loadImage(1L, ROOM, 5L)).containsExactly(1);
        assertError(() -> service.loadImage(1L, ROOM, 6L), MemberErrorCode.CHAT_IMAGE_NOT_FOUND);
        assertError(() -> service.loadImage(1L, ROOM, 7L), MemberErrorCode.CHAT_IMAGE_NOT_FOUND);
        assertError(() -> service.loadImage(1L, ROOM, 8L), MemberErrorCode.CHAT_IMAGE_NOT_FOUND);
        assertError(() -> service.loadImage(3L, ROOM, 5L), MemberErrorCode.CHAT_ROOM_NOT_FOUND);
    }

    @Test
    @DisplayName("친구를 삭제하면 지난 대화는 보이지만 보낼 수 없다")
    void unfriended() {
        ReflectionTestUtils.setField(friend, "status", com.nova.anonymousplanet.member.constant.FriendRequestStatusCode.ENDED);
        when(messages.findByRoomIdAndIdLessThanOrderByIdDesc(eq(ROOM), anyLong(), any())).thenReturn(messages(1));
        ChatDto.MessagesResponse found = service.getMessages(1L, ROOM, new ChatDto.MessagesRequest(null, null, null));
        assertThat(found.messages()).hasSize(1);
        assertThat(found.sendable()).isFalse();
        assertError(() -> service.send(1L, ROOM, "글"), MemberErrorCode.CHAT_NOT_FRIEND);
        verify(messages, never()).save(any());
    }

    @Test
    @DisplayName("남의 채팅방, 닫힌 채팅방, 볼 수 없는 상대의 채팅방은 404")
    void hidden() {
        assertHidden(3L);
        when(recommendationService.isVisible(1L, 2L)).thenReturn(false);
        assertHidden(1L);
        when(recommendationService.isVisible(1L, 2L)).thenReturn(true);
        room.close(NOW);
        assertHidden(1L);
        assertHidden(2L);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"2007-12-26, 1995-01-01", "1995-01-01, 2007-12-26", "-, 1995-01-01"})
    @DisplayName("둘 중 한 명이라도 만 19세 미만이면 친구여도 채팅할 수 없다")
    void minor(LocalDate mine, LocalDate partners) {
        birthDates(mine, partners);
        when(recommendationService.getCards(eq(1L), anyCollection())).thenReturn(Map.of(2L, mock(RecommendationDto.CardResponse.class)));
        assertHidden(1L);
        assertThat(service.getRooms(1L, MemberModeCode.DATING)).isEmpty();
    }

    @Test
    @DisplayName("대화는 항상 오래된 것부터 주고, 하나 더 읽어 더 있는지 알려 준다")
    void paging() {
        room.sent(5L, NOW);
        room.read(2L, 3);
        when(messages.findByRoomIdAndIdLessThanOrderByIdDesc(ROOM, Long.MAX_VALUE, Limit.of(3))).thenReturn(messages(5, 4, 3));
        ChatDto.MessagesResponse latest = service.getMessages(1L, ROOM, new ChatDto.MessagesRequest(null, null, 2));
        assertThat(latest.messages()).extracting(m -> m.messageId() + m.content() + m.mine()).containsExactly("4글4false", "5글5true");
        assertThat(latest.hasMore()).isTrue();
        assertThat(latest.partnerReadMessageId()).isEqualTo(3);
        assertThat(latest.sendable()).isTrue();

        when(messages.findByRoomIdAndIdLessThanOrderByIdDesc(ROOM, 4L, Limit.of(3))).thenReturn(messages(3, 2));
        ChatDto.MessagesResponse older = service.getMessages(1L, ROOM, new ChatDto.MessagesRequest(4L, null, 2));
        assertThat(older.messages()).extracting(ChatDto.MessageResponse::messageId).containsExactly(2L, 3L);
        assertThat(older.hasMore()).isFalse();

        when(messages.findByRoomIdAndIdGreaterThanOrderByIdAsc(ROOM, 2L, Limit.of(3))).thenReturn(messages(3, 4, 5));
        ChatDto.MessagesResponse newer = service.getMessages(1L, ROOM, new ChatDto.MessagesRequest(null, 2L, 2));
        assertThat(newer.messages()).extracting(ChatDto.MessageResponse::messageId).containsExactly(3L, 4L);
        assertThat(newer.hasMore()).isTrue();
    }

    @Test
    @DisplayName("읽음은 뒤로 돌아가지 않고, 마지막 대화를 넘지 않으며, 상대의 읽음은 그대로다")
    void read() {
        room.sent(5L, NOW);
        service.read(1L, ROOM, 4);
        service.read(1L, ROOM, 2);
        assertThat(room.getUser1ReadMessageId()).isEqualTo(4);
        service.read(1L, ROOM, 999);
        assertThat(room.getUser1ReadMessageId()).isEqualTo(5);
        assertThat(room.getUser2ReadMessageId()).isZero();
    }

    @Test
    @DisplayName("목록: 대화가 없어도 나오고, 볼 수 없는 상대는 빠지며, 안 읽은 수와 보낼 수 있는지를 준다")
    void rooms() {
        RecommendationDto.CardResponse card = new RecommendationDto.CardResponse("partner", "별빛", 31, "서울", null, List.of(), 80, List.of(), null);
        assertThat(service.getRooms(1L, MemberModeCode.DATING)).as("카드가 없는 상대").isEmpty();

        when(recommendationService.getCards(1L, List.of(2L))).thenReturn(Map.of(2L, card));
        assertThat(service.getRooms(1L, MemberModeCode.DATING)).containsExactly(new ChatDto.RoomResponse(ROOM, MemberModeCode.DATING, card, null, NOW.minusDays(1), 0, false, null, false));

        room.sent(6L, NOW);
        when(messages.findAllById(List.of(6L))).thenReturn(messages(6));
        when(messages.countUnread(1L, List.of(ROOM))).thenReturn(List.of(new ChatMessageRepository.Unread(ROOM, 2L)));
        when(requests.findFriends(eq(MemberModeCode.DATING), eq(1L), any())).thenReturn(List.of(friend));
        assertThat(service.getRooms(1L, MemberModeCode.DATING)).containsExactly(new ChatDto.RoomResponse(ROOM, MemberModeCode.DATING, card,
                new ChatDto.MessageResponse(6L, false, "글6", null, NOW), NOW, 2, true, NOW.plusDays(13), true));
    }

    @Test
    @DisplayName("소개팅/맞선 친구여도 친구찾기 채팅방에서는 보낼 수 없다")
    void otherModeFriend() {
        ReflectionTestUtils.setField(room, "mode", MemberModeCode.FRIEND);
        assertThatThrownBy(() -> service.send(1L, ROOM, "글"))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.CHAT_NOT_FRIEND));
    }

    @Test
    @DisplayName("신호: 보내면 두 회원에게 알리고, 읽음은 더 읽었을 때만 알린다")
    void signals() {
        service.send(1L, ROOM, "글");
        verify(events).publishEvent(new ChatSignal(ChatSignalTypeCode.NEW_MESSAGE, ROOM, List.of(1L, 2L)));

        ChatSignal read = new ChatSignal(ChatSignalTypeCode.READ, ROOM, List.of(1L, 2L));
        service.read(2L, ROOM, 100L);
        verify(events).publishEvent(read);
        service.read(2L, ROOM, 100L);
        service.read(2L, ROOM, 50L);
        service.read(2L, ROOM, 999L);
        verify(events, times(1)).publishEvent(read);
    }
}
