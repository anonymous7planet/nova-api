package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

    /** 해당 권한·상태의 계정 수 (예: 탈퇴하지 않은 ADMIN 수) */
    long countByRoleAndStatusNot(UserRoleCode role, UserStatusCode status);

    boolean existsByRole(UserRoleCode role);
}
