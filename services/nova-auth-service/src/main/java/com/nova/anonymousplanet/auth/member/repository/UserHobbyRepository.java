package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserHobbyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserHobbyRepository
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 회원 관심사 저장소 (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserHobbyRepository extends JpaRepository<UserHobbyEntity, Long> {
}
