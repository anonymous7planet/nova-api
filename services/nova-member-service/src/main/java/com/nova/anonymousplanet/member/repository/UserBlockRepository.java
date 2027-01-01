package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.dto.v1.BlockDto;
import com.nova.anonymousplanet.member.entity.UserBlockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : UserBlockRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserBlockRepository extends JpaRepository<UserBlockEntity, Long> {

    boolean existsByUserIdAndTargetUserId(Long userId, Long targetUserId);

    void deleteByUserIdAndTargetUserId(Long userId, Long targetUserId);

    /** 내가 차단한 회원. 나중에 차단한 회원부터 */
    @Query("""
            select new com.nova.anonymousplanet.member.dto.v1.BlockDto$BlockResponse(p.userUuid, p.nickname, b.createdAt)
            from UserBlockEntity b join UserProfileEntity p on p.id = b.targetUserId
            where b.userId = :userId
            order by b.id desc
            """)
    List<BlockDto.BlockResponse> findBlocks(@Param("userId") Long userId);

    long countByUserId(Long userId);
}
