package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.NotificationDto;
import com.nova.anonymousplanet.auth.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.auth.member.entity.UserNotificationEntity;
import com.nova.anonymousplanet.auth.member.repository.UserNotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : NotificationService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림함
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    /** 이 기간이 지난 알림은 읽었는지와 관계없이 매일 새벽에 지운다 */
    static final int KEEP_DAYS = 90;
    /** 한 번에 지우는 수. 오래 잠그지 않도록 나눠서 지운다 */
    static final int BATCH = 1_000;

    private final UserNotificationRepository userNotificationRepository;
    private final RecommendationService recommendationService;
    private final Clock clock;

    /** 최근 것부터. 지금 볼 수 없는 회원(정지·탈퇴·차단·신고)이 만든 알림은 목록과 안 읽은 수에서 뺀다 */
    @Transactional(readOnly = true)
    public NotificationDto.ListResponse getNotifications(Long userId, NotificationDto.SearchRequest request) {
        List<MemberModeCode> modes = modesOf(request.mode());
        // 더 있는지 알 수 있게 하나 더 읽는다
        List<UserNotificationEntity> found = userNotificationRepository.findBefore(
                userId, modes, request.before() == null ? Long.MAX_VALUE : request.before(), Limit.of(request.size() + 1));
        boolean hasMore = found.size() > request.size();
        List<UserNotificationEntity> page = hasMore ? found.subList(0, request.size()) : found;
        List<UserNotificationRepository.Unread> unread = userNotificationRepository.countUnread(userId, modes);

        Map<Long, RecommendationDto.CardResponse> members = recommendationService.getCards(userId, Stream.concat(
                page.stream().map(UserNotificationEntity::getActorUserId),
                unread.stream().map(UserNotificationRepository.Unread::actorUserId)).filter(Objects::nonNull).collect(Collectors.toSet()));
        return new NotificationDto.ListResponse(
                page.stream().filter(n -> isShown(n.getActorUserId(), members)).map(n -> toResponse(n, members)).toList(),
                unread.stream().filter(u -> isShown(u.actorUserId(), members)).mapToLong(UserNotificationRepository.Unread::count).sum(),
                hasMore ? page.getLast().getId() : null);
    }

    /** 이 번호까지 모두 읽은 것으로 한다. 모드를 받으면 그 모드의 알림과 계정 알림만 */
    @Transactional
    public void read(Long userId, Long notificationId, MemberModeCode mode) {
        userNotificationRepository.read(userId, modesOf(mode), notificationId, LocalDateTime.now(clock));
    }

    /** 부르는 쪽의 트랜잭션에 참여한다. 알릴 일이 취소되면 알림도 남지 않는다. 제재·문의·가입 승인 같은 계정 알림은 mode 가 null 이다 */
    @Transactional
    public void notify(Long userId, NotificationTypeCode type, MemberModeCode mode, Long actorUserId, Long referenceId) {
        userNotificationRepository.save(UserNotificationEntity.create(userId, type, mode, actorUserId, referenceId, LocalDateTime.now(clock)));
    }

    /** 요청이나 제재를 취소했을 때 그 알림을 지운다 */
    @Transactional
    public void withdraw(Long userId, NotificationTypeCode type, Long referenceId) {
        userNotificationRepository.deleteReference(userId, type, referenceId);
    }

    /** 차단하거나 신고했을 때 서로에게서 받은 알림을 지운다. 차단을 풀어도 돌아오지 않는다 */
    @Transactional
    public void separate(Long userId, Long otherUserId) {
        userNotificationRepository.deleteBetween(userId, otherUserId);
    }

    @Scheduled(cron = "0 40 4 * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        LocalDateTime before = LocalDateTime.now(clock).minusDays(KEEP_DAYS);
        long total = 0;
        int deleted;
        do {
            deleted = userNotificationRepository.deleteOlderThan(before, BATCH);
            total += deleted;
        } while (deleted == BATCH);
        if (total > 0) {
            log.info("보관 기간이 지난 회원 알림 삭제 count={}, before={}", total, before);
        }
    }

    /** 모드를 받지 않으면 두 모드 모두 */
    private static List<MemberModeCode> modesOf(MemberModeCode mode) {
        return mode == null ? List.of(MemberModeCode.values()) : List.of(mode);
    }

    private static boolean isShown(Long actorUserId, Map<Long, RecommendationDto.CardResponse> members) {
        return actorUserId == null || members.containsKey(actorUserId);
    }

    private static NotificationDto.NotificationResponse toResponse(UserNotificationEntity notification, Map<Long, RecommendationDto.CardResponse> members) {
        return new NotificationDto.NotificationResponse(notification.getId(), notification.getType(), notification.getMode(),
                notification.getActorUserId() == null ? null : members.get(notification.getActorUserId()),
                notification.getReferenceId(), notification.getReadAt() != null, notification.getNotifiedAt());
    }
}
