package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Collection;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : UserProfileRepository
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 회원 프로필 저장소 (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserProfileRepository extends JpaRepository<UserProfileEntity, Long>, JpaSpecificationExecutor<UserProfileEntity> {

    /** 이 회원의 소개·차단 처리를 한 번에 하나씩 하게 한다. 같은 회원이 동시에 두 번 부르면 뒤에 온 쪽이 기다린다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from UserProfileEntity p where p.id = :userId")
    Optional<UserProfileEntity> findForUpdate(@Param("userId") Long userId);

    /** 여러 회원을 번호 순서로 잠근다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from UserProfileEntity p where p.id in :userIds order by p.id")
    List<UserProfileEntity> findAllForUpdate(@Param("userIds") Collection<Long> userIds);

    /** 이 날까지 태어난 회원을 맞선으로 옮긴다. 승인 대기(NONE)는 승인할 때 정하므로 두고, 이미 맞선이면 건드리지 않는다 */
    /** 접속하면 미접속 안내와 휴면이 풀린다. 늦게 온 옛 기록은 무시한다 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserProfileEntity p set p.lastAccessAt = :at, p.inactiveNoticeDay = 0, p.inactiveWarnedAt = null, p.dormantAt = null"
            + " where p.id = :userId and (p.lastAccessAt is null or p.lastAccessAt < :at)")
    void recordAccess(@Param("userId") Long userId, @Param("at") LocalDateTime at);

    @Modifying
    @Query(value = "insert ignore into tb_user_access_day (user_id, access_date) values (:userId, :day)", nativeQuery = true)
    void addAccessDay(@Param("userId") Long userId, @Param("day") LocalDate day);

    /** until 이전에 마지막으로 접속했고 아직 30일 처리를 하지 않은 정상 회원 */
    @Query("select p.id from UserProfileEntity p where p.lastAccessAt < :until and p.inactiveNoticeDay < 30"
            + " and p.accountStatus = com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL")
    List<Long> findInactive(@Param("until") LocalDateTime until);

    /** bornUntil 까지 태어난, 소개팅을 켠 회원 */
    @Query("""
            select p from UserProfileEntity p where p.birthDate <= :bornUntil
              and p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES
              and p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE
            """)
    List<UserProfileEntity> findDatingBornUntil(@Param("bornUntil") LocalDate bornUntil);

    /** 태어난 날이 (after, until] 인 소개팅 회원 */
    @Query("""
            select p from UserProfileEntity p where p.birthDate > :after and p.birthDate <= :until
              and p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES
              and p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE
            """)
    List<UserProfileEntity> findDatingBornBetween(@Param("after") LocalDate after, @Param("until") LocalDate until);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update UserProfileEntity p set p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH
            where p.birthDate <= :bornUntil and p.serviceMode in (com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE,
                                                                  com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH_PENDING)
            """)
    int moveToMatch(@Param("bornUntil") LocalDate bornUntil);

    /** 이 날보다 뒤에 태어난 회원을 소개팅으로 옮긴다 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update UserProfileEntity p set p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE
            where p.birthDate > :bornAfter and p.serviceMode in (com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH,
                                                                 com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH_PENDING)
            """)
    int moveToDate(@Param("bornAfter") LocalDate bornAfter);

    // --- 계정 사본 맞추기 (AccountEventConsumer). 옛 메시지는 조건에 걸려 아무것도 바꾸지 않는다 ---

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.accountStatus = :status, p.withdrawnAt = :withdrawnAt, p.statusChangedAt = :changedAt where p.id = :userId and (p.statusChangedAt is null or p.statusChangedAt < :changedAt)")
    void copyStatus(@Param("userId") Long userId, @Param("status") UserStatusCode status, @Param("withdrawnAt") LocalDateTime withdrawnAt,
                    @Param("changedAt") Instant changedAt);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.reportCount = p.reportCount + 1 where p.id = :userId")
    void copyReport(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.lastLoginAt = :lastLoginAt where p.id = :userId and (p.lastLoginAt is null or p.lastLoginAt < :lastLoginAt)")
    void copyLastLogin(@Param("userId") Long userId, @Param("lastLoginAt") LocalDateTime lastLoginAt);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.city = :city, p.cityHash = :cityHash, p.district = :district, p.addressChangedAt = :changedAt where p.id = :userId and (p.addressChangedAt is null or p.addressChangedAt < :changedAt)")
    void copyAddress(@Param("userId") Long userId, @Param("city") String city, @Param("cityHash") String cityHash, @Param("district") String district,
                     @Param("changedAt") Instant changedAt);

    /** 닉네임 중복 검사 */
    boolean existsByNickname(String nickname);

    /** 닉네임 중복 검사 (프로필 수정용: 내 프로필은 빼고) */
    boolean existsByNicknameAndIdNot(String nickname, Long id);

    Optional<UserProfileEntity> findByUserUuid(String userUuid);

    /** 번호만 읽는다. 엔티티를 미리 읽어 두면 잠근 뒤에도 옛 값이 보이므로, 잠그기 전에는 이것으로 찾는다 */
    @Query("select p.id from UserProfileEntity p where p.userUuid = :userUuid")
    Optional<Long> findIdByUserUuid(@Param("userUuid") String userUuid);

    /** findForUpdate 와 같고 uuid 로 찾는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from UserProfileEntity p where p.userUuid = :userUuid")
    Optional<UserProfileEntity> findByUserUuidForUpdate(@Param("userUuid") String userUuid);

    java.util.List<UserProfileEntity> findByUserUuidIn(java.util.Collection<String> userUuids);
}
