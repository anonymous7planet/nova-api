package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.FriendRequestDirectionCode;
import com.nova.anonymousplanet.auth.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.auth.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.auth.member.entity.FriendRequestEntity;
import com.nova.anonymousplanet.auth.member.entity.UserRecommendationEntity;
import com.nova.anonymousplanet.auth.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.auth.member.repository.FriendRequestRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserRecommendationRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : FriendServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청 규칙 테스트. 나는 1번, 상대는 2번이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class FriendServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);

    private final FriendRequestRepository requests = mock(FriendRequestRepository.class);
    private final ChatRoomRepository rooms = mock(ChatRoomRepository.class);
    private final UserRecommendationRepository recommendations = mock(UserRecommendationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final RecommendationService recommendationService = mock(RecommendationService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final FriendService service = new FriendService(requests, rooms, recommendations, mock(UserProfileRepository.class), users,
            recommendationService, notifications, Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(users.findByUuid("target")).thenReturn(Optional.of(UserEntity.builder().id(2L).uuid("target").build()));
        when(recommendationService.isVisible(1L, 2L)).thenReturn(true);
        when(recommendations.findByUserIdAndTargetUserId(1L, 2L)).thenReturn(Optional.of(mock(UserRecommendationEntity.class)));
        when(requests.save(any())).thenAnswer(call -> call.getArgument(0));
        when(rooms.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private FriendRequestEntity existing(long from, long to, LocalDateTime requestedAt) {
        FriendRequestEntity request = FriendRequestEntity.create(MemberModeCode.DATING, from, to, requestedAt);
        when(requests.findUsers(10L)).thenReturn(Optional.of(new FriendRequestRepository.Users(from, to)));
        when(requests.findById(10L)).thenReturn(Optional.of(request));
        when(requests.findBetween(MemberModeCode.DATING, 1L, 2L)).thenReturn(List.of(request));
        return request;
    }

    @Test
    @DisplayName("친구가 되면 채팅방이 생기고(이미 있으면 그대로), 차단·신고하면 닫힌다")
    void chatRoom() {
        existing(2, 1, NOW);
        service.accept(1L, 10L);
        ArgumentCaptor<ChatRoomEntity> saved = ArgumentCaptor.forClass(ChatRoomEntity.class);
        verify(rooms).save(saved.capture());
        ChatRoomEntity room = saved.getValue();
        assertThat(List.of(room.getUser1Id(), room.getUser2Id())).containsExactly(1L, 2L);
        assertThat(room.getLastActiveAt()).isEqualTo(NOW);

        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(room));
        existing(2, 1, NOW);
        service.accept(1L, 10L);
        verify(rooms).save(any()); // 새로 만들지 않는다

        service.separate(2L, 1L);
        assertThat(room.getClosedAt()).isEqualTo(NOW);
        assertThat(room.isOpenTo(1L)).isFalse();
    }

    @Test
    @DisplayName("요청은 받은 회원에게, 수락은 보낸 회원에게 알리고, 거절은 알리지 않으며, 취소·차단·신고하면 알림을 지운다")
    void notifications() {
        when(requests.save(any())).thenAnswer(call -> {
            ReflectionTestUtils.setField(call.<Object>getArgument(0), "id", 10L);
            return call.getArgument(0);
        });
        service.request(1L, MemberModeCode.DATING, "target");
        verify(notifications).notify(2L, NotificationTypeCode.FRIEND_REQUEST_RECEIVED, MemberModeCode.DATING, 1L, 10L);

        existing(1, 2, NOW);
        service.reject(2L, 10L);
        verifyNoMoreInteractions(notifications);
        service.cancel(1L, 10L);
        verify(notifications).withdraw(2L, NotificationTypeCode.FRIEND_REQUEST_RECEIVED, 10L);

        ChatRoomEntity room = mock(ChatRoomEntity.class);
        when(room.getId()).thenReturn(30L);
        when(room.getMode()).thenReturn(MemberModeCode.DATING);
        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(room));
        when(recommendationService.isVisible(2L, 1L)).thenReturn(true);
        existing(1, 2, NOW);
        service.accept(2L, 10L);
        verify(notifications).notify(1L, NotificationTypeCode.FRIEND_ACCEPTED, MemberModeCode.DATING, 2L, 30L);

        service.separate(2L, 1L);
        verify(notifications).separate(2L, 1L);
        verifyNoMoreInteractions(notifications);
    }

    @Test
    @DisplayName("친구찾기 요청은 모임이 생길 때까지 소개된 회원에게도 보낼 수 없다")
    void friendModeRequest() {
        assertError(() -> service.request(1L, MemberModeCode.FRIEND, "target"), AuthErrorCode.USER_NOT_FOUND);
        verify(requests, never()).save(any());
    }

    @Test
    @DisplayName("다른 모드의 채팅방이 있어도 그 모드의 채팅방을 새로 만들고, 차단·신고하면 두 모드의 채팅방이 모두 닫힌다")
    void roomPerMode() {
        ChatRoomEntity friendRoom = ChatRoomEntity.open(MemberModeCode.FRIEND, 1L, 2L, NOW);
        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(friendRoom));
        existing(2, 1, NOW);
        service.accept(1L, 10L);
        ArgumentCaptor<ChatRoomEntity> saved = ArgumentCaptor.forClass(ChatRoomEntity.class);
        verify(rooms).save(saved.capture());
        assertThat(saved.getValue().getMode()).isEqualTo(MemberModeCode.DATING);

        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(friendRoom, saved.getValue()));
        service.separate(1L, 2L);
        assertThat(friendRoom.getClosedAt()).isEqualTo(NOW);
        assertThat(saved.getValue().getClosedAt()).isEqualTo(NOW);
        verify(requests).end(eq(List.of(MemberModeCode.values())), eq(1L), eq(2L), any(), eq(NOW));
    }

    @Test
    @DisplayName("친구 삭제는 받은 모드만 끝내고 채팅방은 닫지 않는다")
    void unfriendOneMode() {
        service.unfriend(1L, MemberModeCode.FRIEND, "target");
        verify(requests).end(List.of(MemberModeCode.FRIEND), 1L, 2L, List.of(FriendRequestStatusCode.ACCEPTED), NOW);
        verifyNoMoreInteractions(rooms);
    }

    /** 친구였다가 NOW - 1일에 삭제한 사이 */
    private FriendRequestEntity deleted(MemberModeCode mode, long from, long to) {
        FriendRequestEntity request = FriendRequestEntity.create(mode, from, to, NOW.minusDays(5));
        when(requests.findBetween(mode, 1L, 2L)).thenReturn(List.of(request));
        request.accept(NOW.minusDays(4));
        ReflectionTestUtils.setField(request, "status", FriendRequestStatusCode.ENDED);
        ReflectionTestUtils.setField(request, "endedAt", NOW.minusDays(1));
        return request;
    }

    @ParameterizedTest
    @EnumSource(MemberModeCode.class)
    @DisplayName("친구를 삭제하면 전에 보낸 회원도 받은 회원도 소개 없이 다시 한 번 요청할 수 있고, 다시 친구가 되면 예전 채팅방을 이어서 쓴다")
    void requestAgain(MemberModeCode mode) {
        when(recommendations.findByUserIdAndTargetUserId(1L, 2L)).thenReturn(Optional.empty());
        ChatRoomEntity room = ChatRoomEntity.open(mode, 1L, 2L, NOW.minusDays(4));
        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(room));

        // 전에 보낸 회원: 기록을 다시 쓴다
        FriendRequestEntity mine = deleted(mode, 1, 2);
        assertThat(service.request(1L, mode, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
        assertThat(mine.getRequestedAt()).isEqualTo(NOW);
        assertThat(mine.getAcceptedAt()).isNull();
        assertThat(mine.isAnswerable(NOW)).isTrue();
        verify(requests, never()).save(any());
        assertError(() -> service.request(1L, mode, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);
        mine.reject(NOW); // 다시 보낸 것도 거절당하면 끝이다
        assertError(() -> service.request(1L, mode, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);

        // 전에 받은 회원: 새 요청. 전에 내가 보냈다가 끝난 요청이 있어도 삭제하기 전 것이면 막지 않는다
        FriendRequestEntity theirs = deleted(mode, 2, 1);
        assertThat(service.request(1L, mode, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
        verify(requests).save(any());
        FriendRequestEntity old = FriendRequestEntity.create(mode, 1L, 2L, NOW.minusDays(20));
        old.cancel(NOW.minusDays(19));
        theirs.requestAgain(NOW.minusDays(8)); // 상대가 다시 보냈지만 기간이 지났다
        when(requests.findBetween(mode, 1L, 2L)).thenReturn(List.of(theirs, old));
        assertThat(service.request(1L, mode, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
        assertThat(old.getCancelledAt()).isNull();

        // 상대가 다시 보낸 요청이 있으면 바로 친구가 되고 예전 채팅방을 쓴다
        FriendRequestEntity again = deleted(mode, 2, 1);
        again.requestAgain(NOW);
        assertThat(service.request(1L, mode, "target").status()).isEqualTo(FriendRequestStatusCode.ACCEPTED);
        verify(rooms, never()).save(any());
        assertThat(room.isOpenTo(1L)).isTrue();
    }

    @Test
    @DisplayName("지금 친구이거나, 차단·신고로 채팅방이 닫힌 사이면 다시 요청할 수 없다")
    void requestAgainNotAllowed() {
        ChatRoomEntity room = ChatRoomEntity.open(MemberModeCode.DATING, 1L, 2L, NOW);
        when(rooms.findByUser1IdAndUser2Id(1L, 2L)).thenReturn(List.of(room));
        for (List<Long> way : List.of(List.of(1L, 2L), List.of(2L, 1L))) {
            FriendRequestEntity again = deleted(MemberModeCode.DATING, way.get(0), way.get(1));
            again.requestAgain(NOW);
            again.accept(NOW);
            assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);
        }
        room.close(NOW);
        deleted(MemberModeCode.DATING, 1, 2);
        assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);
        deleted(MemberModeCode.DATING, 2, 1);
        assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);
    }

    private static void assertError(ThrowingCallable call, AuthErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @Test
    @DisplayName("소개된 회원에게 보내면 대기 중으로 저장한다")
    void request() {
        assertThat(service.request(1L, MemberModeCode.DATING, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
        verify(requests).save(any());
    }

    @Test
    @DisplayName("없는 회원, 소개되지 않은 회원, 볼 수 없는 회원에게는 404")
    void requestNotFound() {
        assertError(() -> service.request(1L, MemberModeCode.DATING, "none"), AuthErrorCode.USER_NOT_FOUND);
        when(recommendations.findByUserIdAndTargetUserId(1L, 2L)).thenReturn(Optional.empty());
        assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.USER_NOT_FOUND);
        existing(2, 1, NOW);
        when(recommendationService.isVisible(1L, 2L)).thenReturn(false);
        assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.USER_NOT_FOUND);
        verify(requests, never()).save(any());
    }

    @Test
    @DisplayName("한 사람에게 한 번만 보낼 수 있다. 취소했거나 기간이 지났어도 같다")
    void requestOnce() {
        existing(1, 2, NOW.minusDays(30)).cancel(NOW.minusDays(29));
        assertError(() -> service.request(1L, MemberModeCode.DATING, "target"), AuthErrorCode.FRIEND_REQUEST_ALREADY_SENT);
    }

    @Test
    @DisplayName("상대가 보낸 요청이 있으면 소개되지 않았어도 바로 친구가 된다. 내가 거절했던 것도 기간 안이면 같다")
    void requestEachOther() {
        when(recommendations.findByUserIdAndTargetUserId(1L, 2L)).thenReturn(Optional.empty());
        existing(2, 1, NOW.minusDays(1));
        assertThat(service.request(1L, MemberModeCode.DATING, "target").status()).isEqualTo(FriendRequestStatusCode.ACCEPTED);

        FriendRequestEntity rejected = existing(2, 1, NOW.minusDays(1));
        rejected.reject(NOW.minusHours(1));
        assertThat(service.request(1L, MemberModeCode.DATING, "target").status()).isEqualTo(FriendRequestStatusCode.ACCEPTED);
        assertThat(rejected.getAcceptedAt()).isEqualTo(NOW);
        verify(requests, never()).save(any());
    }

    @Test
    @DisplayName("상대가 취소했거나 기간이 지난 요청으로는 친구가 되지 않고 새 요청이 된다")
    void requestAfterTheirsEnded() {
        existing(2, 1, NOW.minusDays(1)).cancel(NOW);
        assertThat(service.request(1L, MemberModeCode.DATING, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
        existing(2, 1, NOW.minusDays(7));
        assertThat(service.request(1L, MemberModeCode.DATING, "target").status()).isEqualTo(FriendRequestStatusCode.PENDING);
    }

    @ParameterizedTest
    @CsvSource({"1, true", "0, false"})
    @DisplayName("7일이 되기 1초 전까지만 답하고 취소할 수 있다")
    void expiry(int secondsLeft, boolean allowed) {
        LocalDateTime requestedAt = NOW.minusDays(7).plusSeconds(secondsLeft);
        existing(2, 1, requestedAt);
        if (allowed) {
            service.accept(1L, 10L);
        } else {
            assertError(() -> service.accept(1L, 10L), AuthErrorCode.FRIEND_REQUEST_CLOSED);
            assertError(() -> service.reject(1L, 10L), AuthErrorCode.FRIEND_REQUEST_CLOSED);
        }
        existing(1, 2, requestedAt);
        if (allowed) {
            service.cancel(1L, 10L);
        } else {
            assertError(() -> service.cancel(1L, 10L), AuthErrorCode.FRIEND_REQUEST_CLOSED);
        }
    }

    @Test
    @DisplayName("보낸 사람은 답할 수 없고 받은 사람은 취소할 수 없다. 남의 요청과 없는 요청은 404")
    void owner() {
        existing(1, 2, NOW);
        assertError(() -> service.accept(1L, 10L), AuthErrorCode.FRIEND_REQUEST_NOT_FOUND);
        assertError(() -> service.reject(1L, 10L), AuthErrorCode.FRIEND_REQUEST_NOT_FOUND);
        assertError(() -> service.cancel(2L, 10L), AuthErrorCode.FRIEND_REQUEST_NOT_FOUND);
        assertError(() -> service.accept(3L, 10L), AuthErrorCode.FRIEND_REQUEST_NOT_FOUND);
        assertError(() -> service.accept(1L, 99L), AuthErrorCode.FRIEND_REQUEST_NOT_FOUND);
    }

    @Test
    @DisplayName("이미 답한 요청에는 다시 답할 수 없고, 볼 수 없게 된 회원의 요청은 수락할 수 없다")
    void answered() {
        existing(2, 1, NOW).reject(NOW);
        assertError(() -> service.accept(1L, 10L), AuthErrorCode.FRIEND_REQUEST_CLOSED);
        existing(2, 1, NOW);
        when(recommendationService.isVisible(1L, 2L)).thenReturn(false);
        assertError(() -> service.accept(1L, 10L), AuthErrorCode.USER_NOT_FOUND);
    }

    @Test
    @DisplayName("거절당한 요청도 대기 중인 요청과 똑같이 취소되고, 거절 기록은 남는다")
    void cancelRejected() {
        FriendRequestEntity request = existing(1, 2, NOW.minusDays(1));
        request.reject(NOW.minusHours(1));
        service.cancel(1L, 10L);
        assertThat(request.getStatus()).isEqualTo(FriendRequestStatusCode.REJECTED);
        assertThat(request.getCancelledAt()).isEqualTo(NOW);
        assertError(() -> service.cancel(1L, 10L), AuthErrorCode.FRIEND_REQUEST_CLOSED);
    }

    @Test
    @DisplayName("보낸 목록: 거절은 기간이 끝날 때까지 대기 중으로 보이고, 볼 수 없는 회원은 빠진다")
    void sentList() {
        FriendRequestEntity rejected = FriendRequestEntity.create(MemberModeCode.DATING, 1L, 2L, NOW.minusDays(1));
        rejected.reject(NOW);
        FriendRequestEntity expired = FriendRequestEntity.create(MemberModeCode.DATING, 1L, 3L, NOW.minusDays(7));
        FriendRequestEntity accepted = FriendRequestEntity.create(MemberModeCode.DATING, 1L, 4L, NOW.minusDays(30));
        accepted.accept(NOW.minusDays(29));
        FriendRequestEntity hidden = FriendRequestEntity.create(MemberModeCode.DATING, 1L, 5L, NOW);
        when(requests.findByModeAndRequesterUserIdAndCancelledAtIsNullOrderByRequestedAtDescIdDesc(eq(MemberModeCode.DATING), anyLong(), any())).thenReturn(List.of(rejected, expired, accepted, hidden));
        when(recommendationService.getCards(1L, List.of(2L, 3L, 4L, 5L))).thenReturn(Map.of(2L, card("a"), 3L, card("b"), 4L, card("c")));

        assertThat(service.getRequests(1L, MemberModeCode.DATING, FriendRequestDirectionCode.SENT)).extracting(r -> r.member().userUuid() + ":" + r.status())
                .containsExactly("a:PENDING", "b:ENDED", "c:ACCEPTED");
    }

    private static RecommendationDto.CardResponse card(String uuid) {
        return new RecommendationDto.CardResponse(uuid, uuid, 30, "서울", null, List.of(), 50, List.of());
    }
}
