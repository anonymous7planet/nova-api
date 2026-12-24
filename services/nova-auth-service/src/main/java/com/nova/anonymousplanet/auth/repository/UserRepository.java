package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    /** 아이디가 있는 해당 권한·상태의 계정 수 (예: 로그인할 수 있는 ADMIN 수) */
    long countByRoleAndStatusAndLoginIdIsNotNull(UserRoleCode role, UserStatusCode status);

    /** 관리자 목록 (먼저 만든 순서). 이름을 읽어야 하므로 개인정보를 함께 가져온다 */
    @EntityGraph(attributePaths = "privacy")
    List<UserEntity> findAllByRoleInAndStatusNotOrderById(Collection<UserRoleCode> roles, UserStatusCode status);

    boolean existsByRole(UserRoleCode role);

    /** 관리자 로그인 아이디(소문자)로 찾기 */
    Optional<UserEntity> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    /** 해당 권한의 계정 중 그 상태가 아닌 것 (예: 탈퇴하지 않은 ADMIN) */
    List<UserEntity> findAllByRoleAndStatusNot(UserRoleCode role, UserStatusCode status);
}
