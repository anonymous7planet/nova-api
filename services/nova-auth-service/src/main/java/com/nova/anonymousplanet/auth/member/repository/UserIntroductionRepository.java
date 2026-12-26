package com.nova.anonymousplanet.auth.member.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserIntroductionRepository
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 회원 자기소개 저장소 (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserIntroductionRepository extends JpaRepository<UserIntroductionEntity, Long> {

    /** 내 자기소개 (저장한 순서) */
    List<UserIntroductionEntity> findByUserIdOrderByIdAsc(Long userId);

    boolean existsByUserId(Long userId);

    /** 내 자기소개 모두 삭제 (전체 교체용) */
    @Modifying(flushAutomatically = true)
    @Query("delete from UserIntroductionEntity i where i.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
