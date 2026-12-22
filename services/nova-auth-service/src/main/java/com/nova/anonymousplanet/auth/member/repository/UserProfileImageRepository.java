package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserProfileImageRepository
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 회원 프로필 사진 저장소 (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserProfileImageRepository extends JpaRepository<UserProfileImageEntity, Long> {

    /** 회원의 사진 (노출 순서대로) */
    List<UserProfileImageEntity> findByUserIdOrderBySortOrderAsc(Long userId);

    /** 지금 쓰고 있는 사진인지 (교체해서 지운 사진은 보여 주지 않는다) */
    boolean existsByImageUrl(String imageUrl);
}
