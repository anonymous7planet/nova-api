package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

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
public interface UserProfileRepository extends JpaRepository<UserProfileEntity, Long> {

    /** 닉네임 중복 검사 */
    boolean existsByNickname(String nickname);

    /** 닉네임 중복 검사 (프로필 수정용: 내 프로필은 빼고) */
    boolean existsByNicknameAndIdNot(String nickname, Long id);
}
