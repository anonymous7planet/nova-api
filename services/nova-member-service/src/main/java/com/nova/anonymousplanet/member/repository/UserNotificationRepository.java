package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserNotificationEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : UserNotificationRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserNotificationRepository extends JpaRepository<UserNotificationEntity, Long> {

    /** 받은 모드의 알림과 계정 알림(모드 없음) */
    String OF_MODES = " and (n.mode is null or n.mode in :modes)";

    /** 이 번호보다 앞의 알림. 최근 것부터 */
    @Query("select n from UserNotificationEntity n where n.userId = :userId and n.id < :before" + OF_MODES + " order by n.id desc")
    List<UserNotificationEntity> findBefore(@Param("userId") Long userId, @Param("modes") Collection<MemberModeCode> modes, @Param("before") Long before, Limit limit);

    /** 안 읽은 알림 수. 볼 수 없는 회원의 알림을 뺄 수 있게 상대 회원별로 센다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.UserNotificationRepository$Unread(n.actorUserId, count(n))
            from UserNotificationEntity n where n.userId = :userId and n.readAt is null
            """ + OF_MODES + " group by n.actorUserId")
    List<Unread> countUnread(@Param("userId") Long userId, @Param("modes") Collection<MemberModeCode> modes);

    /** 이 번호까지 읽은 것으로 한다. 이미 읽은 것의 일시는 바꾸지 않는다 */
    @Modifying
    @Query("update UserNotificationEntity n set n.readAt = :now where n.userId = :userId and n.id <= :notificationId and n.readAt is null" + OF_MODES)
    void read(@Param("userId") Long userId, @Param("modes") Collection<MemberModeCode> modes, @Param("notificationId") Long notificationId, @Param("now") LocalDateTime now);

    /** 취소된 일의 알림을 지운다 */
    @Modifying
    @Query("delete from UserNotificationEntity n where n.userId = :userId and n.type = :type and n.referenceId = :referenceId")
    void deleteReference(@Param("userId") Long userId, @Param("type") NotificationTypeCode type, @Param("referenceId") Long referenceId);

    /** 두 회원이 서로에게서 받은 알림을 지운다 */
    @Modifying
    @Query("""
            delete from UserNotificationEntity n
            where (n.userId = :userId and n.actorUserId = :otherUserId) or (n.userId = :otherUserId and n.actorUserId = :userId)
            """)
    void deleteBetween(@Param("userId") Long userId, @Param("otherUserId") Long otherUserId);

    boolean existsByUserIdAndTypeAndReferenceIdAndReadAtIsNull(Long userId, NotificationTypeCode type, Long referenceId);

    /** 채팅방을 읽으면 그 방의 새 채팅 알림도 읽은 것으로 한다 */
    @Modifying
    @Query("update UserNotificationEntity n set n.readAt = :now where n.userId = :userId and n.type = :type and n.referenceId = :referenceId and n.readAt is null")
    void readReference(@Param("userId") Long userId, @Param("type") NotificationTypeCode type, @Param("referenceId") Long referenceId, @Param("now") LocalDateTime now);

    @Modifying
    @Query("delete from UserNotificationEntity n where n.userId in :userIds and n.type = :type")
    void deleteType(@Param("userIds") Collection<Long> userIds, @Param("type") NotificationTypeCode type);

    /** 기준보다 오래된 알림을 정해진 수만큼 지운다 */
    @Transactional
    @Modifying
    @Query(value = "delete from tb_user_notification where notified_at < :before limit :size", nativeQuery = true)
    int deleteOlderThan(@Param("before") LocalDateTime before, @Param("size") int size);

    /** @param actorUserId 알림을 생기게 한 회원. 없으면 null */
    record Unread(Long actorUserId, long count) {
    }
}
