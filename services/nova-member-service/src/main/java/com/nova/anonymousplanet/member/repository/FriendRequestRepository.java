package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.entity.FriendRequestEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : FriendRequestRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface FriendRequestRepository extends JpaRepository<FriendRequestEntity, Long> {

    String BETWEEN = """
             ((f.requesterUserId = :userId and f.receiverUserId = :otherUserId)
               or (f.requesterUserId = :otherUserId and f.receiverUserId = :userId))
            """;

    /** 이 모드에서 두 회원 사이의 요청. 서로 한 번씩 보낼 수 있어 최대 2개다 */
    @Query("select f from FriendRequestEntity f where f.mode = :mode and " + BETWEEN)
    List<FriendRequestEntity> findBetween(@Param("mode") MemberModeCode mode, @Param("userId") Long userId, @Param("otherUserId") Long otherUserId);

    /** 잠그기 전에 누구 사이의 요청인지만 읽는다 */
    @Query("select new com.nova.anonymousplanet.member.repository.FriendRequestRepository$Users(f.requesterUserId, f.receiverUserId) from FriendRequestEntity f where f.id = :requestId")
    Optional<Users> findUsers(@Param("requestId") Long requestId);

    /** 아직 답할 수 있는 받은 요청 */
    List<FriendRequestEntity> findByModeAndReceiverUserIdAndStatusAndRequestedAtAfterOrderByRequestedAtDescIdDesc(MemberModeCode mode, Long receiverUserId, FriendRequestStatusCode status, LocalDateTime since);

    /** 취소하지 않은 보낸 요청 */
    List<FriendRequestEntity> findByModeAndRequesterUserIdAndCancelledAtIsNullOrderByRequestedAtDescIdDesc(MemberModeCode mode, Long requesterUserId, Limit limit);

    /** 친구. 최근에 친구가 된 순 */
    @Query("select f from FriendRequestEntity f where f.mode = :mode and (f.requesterUserId = :userId or f.receiverUserId = :userId) and f.status = :status order by f.acceptedAt desc, f.id desc")
    List<FriendRequestEntity> findFriends(@Param("mode") MemberModeCode mode, @Param("userId") Long userId, @Param("status") FriendRequestStatusCode status);

    /** 두 회원 사이의 요청·친구 관계를 받은 모드에서만 끝낸다. 끝낸 것만 바꾸므로 거절·취소 기록은 그대로다 */
    @Modifying
    @Query("update FriendRequestEntity f set f.status = com.nova.anonymousplanet.member.constant.FriendRequestStatusCode.ENDED, f.endedAt = :now where f.mode in :modes and f.status in :statuses and " + BETWEEN)
    void end(@Param("modes") Collection<MemberModeCode> modes, @Param("userId") Long userId, @Param("otherUserId") Long otherUserId,
             @Param("statuses") Collection<FriendRequestStatusCode> statuses, @Param("now") LocalDateTime now);

    record Users(Long requesterUserId, Long receiverUserId) {
    }

    List<FriendRequestEntity> findByModeAndReceiverUserIdAndRequestedAtAfter(MemberModeCode mode, Long receiverUserId, LocalDateTime since);

    long countByRequesterUserId(Long requesterUserId);

    long countByReceiverUserId(Long receiverUserId);

    /** 지금 친구인 수 (두 모드 합) */
    @Query("select count(f) from FriendRequestEntity f where (f.requesterUserId = :userId or f.receiverUserId = :userId) and f.status = :status and f.endedAt is null")
    long countFriends(@Param("userId") Long userId, @Param("status") FriendRequestStatusCode status);
}
