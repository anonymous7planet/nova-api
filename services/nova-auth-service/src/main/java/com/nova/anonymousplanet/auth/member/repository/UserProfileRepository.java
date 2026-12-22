package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserProfileRepository
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserProfileRepository extends JpaRepository<UserProfileEntity, Long> {
}
