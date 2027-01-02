package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.dto.v1.NotificationDto;
import com.nova.anonymousplanet.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.member.entity.UserNotificationEntity;
import com.nova.anonymousplanet.member.repository.UserNotificationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : NotificationServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림함 테스트. 나는 1번이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class NotificationServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 25, 10, 0);

    private static final List<MemberModeCode> BOTH = List.of(MemberModeCode.values());

    private final UserNotificationRepository repository = mock(UserNotificationRepository.class);
    private final RecommendationService recommendations = mock(RecommendationService.class);
    private final NotificationService service = new NotificationService(repository, mock(com.nova.anonymousplanet.member.repository.UserNotificationSettingRepository.class),
            mock(org.springframework.context.ApplicationEventPublisher.class), recommendations, Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

    private static UserNotificationEntity notification(long id, NotificationTypeCode type, Long actorId) {
        UserNotificationEntity notification = UserNotificationEntity.create(1L, type, actorId == null ? null : MemberModeCode.DATING, actorId, 7L, NOW);
        ReflectionTestUtils.setField(notification, "id", id);
        return notification;
    }

    private static RecommendationDto.CardResponse card(String uuid) {
        return new RecommendationDto.CardResponse(uuid, uuid, 30, "서울", null, List.of(), 50, List.of(), null);
    }

    @Test
    @DisplayName("볼 수 없는 회원의 알림은 목록과 안 읽은 수에서 모두 빠진다")
    void hidesInvisibleMembers() {
        when(repository.findBefore(1L, BOTH, Long.MAX_VALUE, Limit.of(21))).thenReturn(List.of(
                notification(12, NotificationTypeCode.FRIEND_ACCEPTED, 2L), notification(11, NotificationTypeCode.FRIEND_REQUEST_RECEIVED, 3L),
                notification(10, NotificationTypeCode.SIGNUP_APPROVED, null)));
        when(repository.countUnread(1L, BOTH)).thenReturn(List.of(new UserNotificationRepository.Unread(2L, 1), new UserNotificationRepository.Unread(3L, 5),
                new UserNotificationRepository.Unread(4L, 2), new UserNotificationRepository.Unread(null, 1)));
        when(recommendations.getCards(1L, Set.of(2L, 3L, 4L))).thenReturn(Map.of(2L, card("b"), 4L, card("d")));

        NotificationDto.ListResponse result = service.getNotifications(1L, new NotificationDto.SearchRequest(null, null, null));
        assertThat(result.notifications()).extracting(NotificationDto.NotificationResponse::notificationId).containsExactly(12L, 10L);
        assertThat(result.notifications().getFirst().member().userUuid()).isEqualTo("b");
        assertThat(result.notifications().getLast().member()).isNull();
        assertThat(result.unreadCount()).isEqualTo(4);
        assertThat(result.nextBefore()).isNull();
    }

    @Test
    @DisplayName("더 있으면 다음에 넣을 번호를 준다. 마지막 알림이 숨겨져도 그 번호를 줘서 이어서 볼 수 있다")
    void nextBefore() {
        when(repository.findBefore(1L, BOTH, 20L, Limit.of(3))).thenReturn(List.of(
                notification(12, NotificationTypeCode.SANCTIONED, null), notification(11, NotificationTypeCode.FRIEND_ACCEPTED, 3L),
                notification(10, NotificationTypeCode.SIGNUP_REJECTED, null)));
        NotificationDto.ListResponse result = service.getNotifications(1L, new NotificationDto.SearchRequest(20L, 2, null));
        assertThat(result.notifications()).extracting(NotificationDto.NotificationResponse::notificationId).containsExactly(12L);
        assertThat(result.nextBefore()).isEqualTo(11L);
    }

    @Test
    @DisplayName("모드를 넣으면 목록·안 읽은 수·읽음 처리를 모두 그 모드로만 한다")
    void oneMode() {
        List<MemberModeCode> friend = List.of(MemberModeCode.FRIEND);
        when(repository.findBefore(1L, friend, Long.MAX_VALUE, Limit.of(21))).thenReturn(List.of(notification(9, NotificationTypeCode.SANCTIONED, null)));
        when(repository.countUnread(1L, friend)).thenReturn(List.of(new UserNotificationRepository.Unread(null, 1)));
        NotificationDto.ListResponse result = service.getNotifications(1L, new NotificationDto.SearchRequest(null, null, MemberModeCode.FRIEND));
        assertThat(result.notifications()).extracting(NotificationDto.NotificationResponse::mode).containsExactly((MemberModeCode) null);
        assertThat(result.unreadCount()).isEqualTo(1);

        service.read(1L, 9L, MemberModeCode.FRIEND);
        verify(repository).read(1L, friend, 9L, NOW);
    }

    @Test
    @DisplayName("90일이 지난 알림을 남은 것이 없을 때까지 나눠서 지운다")
    void deleteExpired() {
        when(repository.deleteOlderThan(any(), anyInt())).thenReturn(NotificationService.BATCH, 3);
        service.deleteExpired();
        verify(repository, times(2)).deleteOlderThan(NOW.minusDays(90), NotificationService.BATCH);
    }
}
