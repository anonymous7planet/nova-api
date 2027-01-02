package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.core.constant.GenderCode;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.domain.Limit;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : UserRepository
 * author : Jinhong Min
 * date : 2025-10-28
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-10-28      Jinhong Min      최초 생성
 * ==============================================
 */
@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmailHash(String emailHash);

    boolean existsByEmailHash(String emailHash);

    boolean existsByCiHash(String ciHash);

    Optional<UserEntity> findByCiHash(String ciHash);

    Optional<UserEntity> findByPhoneNumberHash(String phoneNumberHash);

    /** 같은 본인인증으로 만들었던 다른 계정 (먼저 만든 것부터). 재가입으로 비운 CI 도 찾는다 */
    @Query("select other from UserEntity me, UserEntity other where me.id = :userId and other.id <> me.id"
            + " and coalesce(other.ciHash, other.releasedCiHash) = coalesce(me.ciHash, me.releasedCiHash) order by other.id")
    List<UserEntity> findPastAccounts(@Param("userId") Long userId);

    Optional<UserEntity> findByUuid(String uuid);

    /** 아이디가 있는 해당 권한·상태의 계정 수 (예: 로그인할 수 있는 최고관리자 수) */
    long countByRoleAndStatusAndLoginIdIsNotNull(UserRoleCode role, UserStatusCode status);

    /** 관리자 목록 (먼저 만든 순서). 이름을 읽어야 하므로 개인정보를 함께 가져온다 */
    @EntityGraph(attributePaths = "privacy")
    List<UserEntity> findAllByRoleInAndStatusNotOrderById(Collection<UserRoleCode> roles, UserStatusCode status);

    /** 상태를 바꿀 때 쓴다. 같은 회원을 동시에 바꾸면 뒤에 온 쪽이 기다린다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserEntity u where u.id = :userId")
    Optional<UserEntity> findForUpdate(@Param("userId") Long userId);

    /** findForUpdate 와 같고 uuid 로 찾는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserEntity u where u.uuid = :uuid")
    Optional<UserEntity> findByUuidForUpdate(@Param("uuid") String uuid);

    /** 기간이 끝난 정지. 푸는 동안 다시 정지되지 않게 잠근다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserEntity u where u.status = :suspended and u.suspendedUntil <= :now order by u.id")
    List<UserEntity> findExpiredSuspensions(@Param("suspended") UserStatusCode suspended, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("update UserEntity u set u.reportCount = u.reportCount + 1 where u.id = :userId")
    void increaseReportCount(@Param("userId") Long userId);

    /** 개인정보를 함께 가져와 한 명마다 다시 조회하지 않는다 */
    @EntityGraph(attributePaths = "privacy")
    List<UserEntity> findAllByIdIn(Collection<Long> userIds);

    @Query("select new com.nova.anonymousplanet.auth.repository.UserRepository$LoginId(u.id, u.loginId) from UserEntity u where u.id in :userIds and u.loginId is not null")
    List<LoginId> findLoginIds(@Param("userIds") Collection<Long> userIds);

    @Query("select u.id from UserEntity u where u.role = :role and (u.emailHash = :hash or u.phoneNumberHash = :hash)")
    List<Long> findIdsByContactHash(@Param("role") UserRoleCode role, @Param("hash") String hash);

    /** 기간이 지났는데 아직 개인정보가 남았거나, 재가입을 막을 이유가 사라진 계정. held 는 계속 막을 계정이다 */
    @Query("""
            select u.id from UserEntity u
            where u.id > :afterId and u.role = :role and u.status = :status and u.withdrawnAt < :before
              and (u.purgedAt is null or (u.emailHash not like 'released:%' and u.id not in :held))
            order by u.id
            """)
    List<Long> findPurgeTargets(@Param("afterId") Long afterId, @Param("role") UserRoleCode role, @Param("status") UserStatusCode status,
                                @Param("before") LocalDateTime before, @Param("held") Collection<Long> held, Limit limit);

    boolean existsByRole(UserRoleCode role);

    /** 관리자 로그인 아이디(소문자)로 찾기 */
    Optional<UserEntity> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    /** 해당 권한의 계정 중 그 상태가 아닌 것 (예: 탈퇴하지 않은 최고관리자) */
    List<UserEntity> findAllByRoleAndStatusNot(UserRoleCode role, UserStatusCode status);

    /** 성별 정원에서 자리를 차지하는 회원 수. 탈퇴만 빼고 센다 (정지 회원, 프로필을 아직 저장하지 않은 회원 포함) */
    long countByRoleAndGenderAndStatusNot(UserRoleCode role, GenderCode gender, UserStatusCode status);

    /** 이 시각부터 가입한 회원 수. 가입하고 탈퇴한 사람도 센다 */
    long countByRoleAndCreatedAtGreaterThanEqual(UserRoleCode role, LocalDateTime since);

    record LoginId(Long userId, String loginId) {
    }

    /** 저장된 사는 곳 (암호화된 값). 탈퇴 정리된 회원은 뺀다 */
    @Query("select u.id as userId, p.city as city, p.district as district from UserEntity u join u.privacy p where p.city is not null and p.district is not null")
    List<StoredAddress> findStoredAddresses();

    interface StoredAddress {

        Long getUserId();

        String getCity();

        String getDistrict();
    }
}
