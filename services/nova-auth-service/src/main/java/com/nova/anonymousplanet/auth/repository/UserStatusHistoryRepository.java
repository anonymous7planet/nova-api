package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserStatusHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : UserStatusHistoryRepository
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 상태 이력
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserStatusHistoryRepository extends JpaRepository<UserStatusHistoryEntity, Long> {

    List<UserStatusHistoryEntity> findByUserIdOrderByIdDesc(Long userId);
}
