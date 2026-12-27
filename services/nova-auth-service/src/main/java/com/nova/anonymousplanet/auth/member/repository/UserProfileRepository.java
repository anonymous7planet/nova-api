package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Collection;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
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

    // --- 계정 사본 맞추기 (MemberAccountCopier). 계정을 먼저 저장(flush)해, 잠그는 순서를 계정 → 프로필로 맞춘다 ---

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.accountStatus = :status, p.withdrawnAt = :withdrawnAt where p.id = :userId")
    void copyStatus(@Param("userId") Long userId, @Param("status") UserStatusCode status, @Param("withdrawnAt") LocalDateTime withdrawnAt);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.reportCount = p.reportCount + 1 where p.id = :userId")
    void copyReport(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.lastLoginAt = :lastLoginAt where p.id = :userId")
    void copyLastLogin(@Param("userId") Long userId, @Param("lastLoginAt") LocalDateTime lastLoginAt);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.city = :city, p.cityHash = :cityHash, p.district = :district where p.id = :userId")
    void copyAddress(@Param("userId") Long userId, @Param("city") String city, @Param("cityHash") String cityHash, @Param("district") String district);

    @Modifying(flushAutomatically = true)
    @Query("update UserProfileEntity p set p.cityHash = :cityHash where p.id = :userId and p.cityHash is null and p.city = :city")
    void copyCityHash(@Param("userId") Long userId, @Param("city") String city, @Param("cityHash") String cityHash);

    /** 닉네임 중복 검사 */
    boolean existsByNickname(String nickname);

    /** 닉네임 중복 검사 (프로필 수정용: 내 프로필은 빼고) */
    boolean existsByNicknameAndIdNot(String nickname, Long id);

    /** 성별 정원에서 자리를 차지하는 회원 수. 탈퇴만 빼고 센다 (정지 회원 포함) */
    @Query("select count(p) from UserProfileEntity p where p.gender = :gender and p.accountStatus <> :withdrawn")
    long countByGenderAndUserStatusNot(@Param("gender") GenderCode gender, @Param("withdrawn") UserStatusCode withdrawn);

    /** 이 시각부터 가입한 회원 수. 가입하고 탈퇴한 사람도 센다 */
    @Query("select count(p) from UserProfileEntity p where p.joinedAt >= :since")
    long countSignupsSince(@Param("since") LocalDateTime since);

    Optional<UserProfileEntity> findByUserUuid(String userUuid);

    /** 번호만 읽는다. 엔티티를 미리 읽어 두면 잠근 뒤에도 옛 값이 보이므로, 잠그기 전에는 이것으로 찾는다 */
    @Query("select p.id from UserProfileEntity p where p.userUuid = :userUuid")
    Optional<Long> findIdByUserUuid(@Param("userUuid") String userUuid);

    /** findForUpdate 와 같고 uuid 로 찾는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from UserProfileEntity p where p.userUuid = :userUuid")
    Optional<UserProfileEntity> findByUserUuidForUpdate(@Param("userUuid") String userUuid);
}
