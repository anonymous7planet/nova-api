package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : WithdrawnMemberRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 탈퇴 회원의 개인정보를 지울 때 쓰는 조회와 삭제
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface WithdrawnMemberRepository extends Repository<UserEntity, Long> {

    /** 점수가 아직 유효하거나 영구 정지인 제재. 취소한 제재는 뺀다 */
    String ACTIVE_SANCTION = """
             exists (select 1 from UserSanctionEntity s
                     where s.userId = u.id and s.cancelledAt is null and (s.type = :permanent or s.startedAt > :pointsSince))
            """;

    /** 기간이 지났는데 아직 개인정보가 남았거나, 재가입을 막을 이유가 사라진 회원의 번호 */
    @Query("""
            select u.id from UserEntity u
            where u.id > :afterId and u.role = :role and u.status = :status and u.withdrawnAt < :before
              and (u.purgedAt is null or (u.emailHash not like 'released:%' and not
            """ + ACTIVE_SANCTION + ")) order by u.id")
    List<Long> findTargets(@Param("afterId") Long afterId, @Param("role") UserRoleCode role, @Param("status") UserStatusCode status,
                           @Param("before") LocalDateTime before, @Param("permanent") SanctionTypeCode permanent,
                           @Param("pointsSince") LocalDateTime pointsSince, Limit limit);

    /** 재가입을 막아야 하는 제재가 있는지 */
    @Query("select count(u) > 0 from UserEntity u where u.id = :userId and " + ACTIVE_SANCTION)
    boolean hasActiveSanction(@Param("userId") Long userId, @Param("permanent") SanctionTypeCode permanent, @Param("pointsSince") LocalDateTime pointsSince);

    @Query("select r.id from ChatRoomEntity r where r.user1Id = :userId or r.user2Id = :userId")
    List<Long> findRoomIds(@Param("userId") Long userId);

    /** 채팅방의 사진 파일. 신고 증거로도 쓰는 파일은 뺀다 */
    @Query("""
            select m.imageKey from ChatMessageEntity m
            where m.roomId in :roomIds and m.imageKey is not null
              and not exists (select 1 from UserReportMessageEntity r where r.imageKey = m.imageKey)
            """)
    List<String> findChatImageKeys(@Param("roomIds") Collection<Long> roomIds);

    @Modifying
    @Query("delete from ChatMessageEntity m where m.roomId in :roomIds")
    void deleteMessages(@Param("roomIds") Collection<Long> roomIds);

    @Modifying
    @Query("delete from ChatRoomEntity r where r.id in :roomIds")
    void deleteRooms(@Param("roomIds") Collection<Long> roomIds);

    @Query("select f.storageKey from InquiryFileEntity f where f.inquiryId in (select i.id from InquiryEntity i where i.userId = :userId)")
    List<String> findInquiryFileKeys(@Param("userId") Long userId);

    @Modifying
    @Query("delete from InquiryFileEntity f where f.inquiryId in (select i.id from InquiryEntity i where i.userId = :userId)")
    void deleteInquiryFiles(@Param("userId") Long userId);

    @Modifying
    @Query("delete from InquiryEntity i where i.userId = :userId")
    void deleteInquiries(@Param("userId") Long userId);

    /** 관리자가 이 회원에 대해 쓴 메모 */
    @Modifying
    @Query("delete from MemberMemoEntity m where m.userId = :userId")
    void deleteMemos(@Param("userId") Long userId);

    /** 관리자가 이 회원을 이어 주며 적은 이유. 기록은 남긴다 */
    @Modifying
    @Query("update ManualMatchingEntity m set m.reason = null where m.user1Id = :userId or m.user2Id = :userId")
    void clearMatchingReasons(@Param("userId") Long userId);

    /** 이 회원이 받았거나 이 회원 때문에 생긴 알림 */
    @Modifying
    @Query("delete from UserNotificationEntity n where n.userId = :userId or n.actorUserId = :userId")
    void deleteNotifications(@Param("userId") Long userId);

    @Modifying
    @Query("delete from UserIdealEntity i where i.userId = :userId")
    void deleteIdeal(@Param("userId") Long userId);

    @Modifying
    @Query("delete from SurveyAnswerEntity a where a.userId = :userId")
    void deleteSurveyAnswers(@Param("userId") Long userId);
}
