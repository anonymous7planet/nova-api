package com.nova.anonymousplanet.auth.member.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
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

    /** 내 관심사 (저장한 순서) */
    List<UserHobbyEntity> findByUserIdOrderByIdAsc(Long userId);

    boolean existsByUserId(Long userId);

    /** 여러 회원의 관심사를 한 번에 */
    List<UserHobbyEntity> findByUserIdIn(Collection<Long> userIds);

    /** 내 관심사 모두 삭제. 바로 DELETE 를 보내서, 같은 관심사를 다시 넣어도 유니크 키(user_id, hobby_code)에 걸리지 않는다 */
    @Modifying(flushAutomatically = true)
    @Query("delete from UserHobbyEntity h where h.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}
