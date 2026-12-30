package com.nova.anonymousplanet.member.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import com.nova.anonymousplanet.member.entity.UserSpecialtyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/** 회원 특기 */
public interface UserSpecialtyRepository extends JpaRepository<UserSpecialtyEntity, Long> {

    /** 내 특기 (저장한 순서) */
    List<UserSpecialtyEntity> findByUserIdOrderByIdAsc(Long userId);

    boolean existsByUserId(Long userId);

    /** 여러 회원의 특기를 한 번에 */
    List<UserSpecialtyEntity> findByUserIdIn(Collection<Long> userIds);

    /** 내 특기 모두 삭제. 바로 DELETE 를 보내서, 같은 특기를 다시 넣어도 유니크 키(user_id, hobby_code)에 걸리지 않는다 */
    @Modifying(flushAutomatically = true)
    @Query("delete from UserSpecialtyEntity h where h.userId = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
