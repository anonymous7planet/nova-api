package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserIdealEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserIdealRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이상형 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserIdealRepository extends JpaRepository<UserIdealEntity, Long> {
}
