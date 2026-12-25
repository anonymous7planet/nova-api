package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

    /** 기간이 끝난 정지를 모두 푼다 */
    @Modifying
    @Query("""
            update UserEntity u set u.status = :normal, u.isActive = :active,
                u.suspendedReason = null, u.suspendedAt = null, u.suspendedUntil = null
            where u.status = :suspended and u.suspendedUntil <= :now
            """)
    int releaseExpiredSuspensions(@Param("suspended") UserStatusCode suspended, @Param("normal") UserStatusCode normal,
                                  @Param("active") YesNoCode active, @Param("now") LocalDateTime now);

    boolean existsByRole(UserRoleCode role);

    /** 관리자 로그인 아이디(소문자)로 찾기 */
    Optional<UserEntity> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    /** 해당 권한의 계정 중 그 상태가 아닌 것 (예: 탈퇴하지 않은 최고관리자) */
    List<UserEntity> findAllByRoleAndStatusNot(UserRoleCode role, UserStatusCode status);
}
