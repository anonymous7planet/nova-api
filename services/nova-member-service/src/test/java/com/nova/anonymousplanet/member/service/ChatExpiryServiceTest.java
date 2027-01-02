package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ChatExpiryServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 14일 대화 종료와 미리 안내
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class ChatExpiryServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 20, 12, 0);

    private final ChatRoomRepository rooms = mock(ChatRoomRepository.class);
    private final FriendService friends = mock(FriendService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);

    private ChatRoomEntity run(ChatRoomEntity room) {
        doAnswer(call -> {
            call.<Consumer<Object>>getArgument(0).accept(null);
            return null;
        }).when(transaction).executeWithoutResult(any());
        when(rooms.findSilent(any())).thenReturn(List.of(10L));
        when(rooms.findForUpdate(10L)).thenReturn(Optional.of(room));
        new ChatExpiryService(rooms, friends, notifications, transaction, Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC)).run();
        return room;
    }

    private static ChatRoomEntity silentFor(int days) {
        return ChatRoomEntity.open(MemberModeCode.DATING, 1L, 2L, NOW.minusDays(days));
    }

    @Test
    @DisplayName("7일째에 한 번 알리고, 하루 전에 다시 알린다")
    void warn() {
        ChatRoomEntity week = run(silentFor(7));
        assertThat(week.getWeekWarnedAt()).isEqualTo(NOW);
        run(week);
        verify(notifications, times(2)).notify(any(), any(), any(), any(), any());

        assertThat(run(silentFor(13)).getLastWarnedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("14일이 지나도 하루 전 알림을 보내지 않았으면 끝내지 않고, 알린 지 하루 뒤에 끝낸다")
    void endOnlyAfterLastWarning() {
        ChatRoomEntity room = run(silentFor(30));
        verify(friends, never()).endSilentDating(any(), any());
        assertThat(room.getEndsAt()).isEqualTo(NOW.plusDays(1));

        ChatRoomEntity warned = silentFor(15);
        warned.warnedLast(NOW.minusDays(1));
        run(warned);

        verify(friends).endSilentDating(1L, 2L);
        verify(notifications).notify(1L, NotificationTypeCode.CHAT_ENDED, MemberModeCode.DATING, 2L, null);
    }

    @Test
    @DisplayName("두 사람이 모두 말하면 남은 날이 다시 시작하고, 차례는 더 오래 말이 없던 쪽이다")
    void spoke() {
        ChatRoomEntity room = silentFor(10);
        room.warnedWeek(NOW.minusDays(3));

        room.spoke(1L, NOW.minusDays(2));
        assertThat(room.getSilentSince()).as("한 사람만 말하면 그대로").isEqualTo(NOW.minusDays(10));
        assertThat(room.isTurnOf(2L)).isTrue();
        assertThat(room.isTurnOf(1L)).isFalse();

        room.spoke(2L, NOW.minusDays(1));
        assertThat(room.getSilentSince()).isEqualTo(NOW.minusDays(2));
        assertThat(room.getWeekWarnedAt()).isNull();
        assertThat(room.isTurnOf(1L)).isTrue();
    }
}
