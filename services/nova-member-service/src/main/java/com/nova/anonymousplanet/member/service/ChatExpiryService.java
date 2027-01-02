package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.ChatRoomEntity;
import com.nova.anonymousplanet.member.repository.ChatRoomRepository;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ChatExpiryService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 소개팅·맞선 대화가 14일 동안 말이 없으면 끝낸다. 7일째와 하루 전에 알린다. 하루 전 알림을 보내지 못한 대화는 끝내지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatExpiryService {

    private final ChatRoomRepository chatRoomRepository;
    private final FriendService friendService;
    private final NotificationService notificationService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Scheduled(cron = "0 15 * * * *", zone = "Asia/Seoul")
    public void run() {
        for (Long roomId : chatRoomRepository.findSilent(LocalDateTime.now(clock).minusDays(7))) {
            try {
                transactionTemplate.executeWithoutResult(status -> handle(roomId));
            } catch (RuntimeException e) {
                log.warn("말이 없는 대화를 처리하지 못함 roomId={}", roomId, e);
            }
        }
    }

    private void handle(Long roomId) {
        ChatRoomEntity room = chatRoomRepository.findForUpdate(roomId).orElse(null);
        LocalDateTime now = LocalDateTime.now(clock);
        if (room == null || room.getSilentSince().isAfter(now.minusDays(7))) { // 그사이에 대화가 오갔다
            return;
        }
        if (room.getLastWarnedAt() != null && !now.isBefore(room.getEndsAt())) {
            friendService.endSilentDating(room.getUser1Id(), room.getUser2Id());
            notifyBoth(room, NotificationTypeCode.CHAT_ENDED);
        } else if (room.getLastWarnedAt() == null && !now.isBefore(room.getSilentSince().plusDays(ChatRoomEntity.SILENT_DAYS - 1))) {
            room.warnedLast(now);
            notifyBoth(room, NotificationTypeCode.CHAT_ENDING);
        } else if (room.getWeekWarnedAt() == null) {
            room.warnedWeek(now);
            notifyBoth(room, NotificationTypeCode.CHAT_ENDING);
        }
    }

    private void notifyBoth(ChatRoomEntity room, NotificationTypeCode type) {
        for (Long userId : new Long[]{room.getUser1Id(), room.getUser2Id()}) {
            notificationService.notify(userId, type, MemberModeCode.DATING, room.partnerOf(userId), room.getId());
        }
    }
}
