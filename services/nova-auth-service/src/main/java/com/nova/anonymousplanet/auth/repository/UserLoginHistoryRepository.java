package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserLoginHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : UserLoginHistoryRepository
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 접속 기록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserLoginHistoryRepository extends JpaRepository<UserLoginHistoryEntity, Long> {

    /** [날짜, 횟수, 마지막 일시] 최근 날짜부터 */
    @Query(value = "select cast(h.loggedAt as date), count(h), max(h.loggedAt) from UserLoginHistoryEntity h where h.userId = :userId group by cast(h.loggedAt as date) order by cast(h.loggedAt as date) desc",
            countQuery = "select count(distinct cast(h.loggedAt as date)) from UserLoginHistoryEntity h where h.userId = :userId")
    Page<Object[]> findDays(@Param("userId") Long userId, Pageable pageable);

    List<UserLoginHistoryEntity> findByUserIdAndLoggedAtGreaterThanEqualAndLoggedAtLessThanOrderByIdDesc(Long userId, LocalDateTime from, LocalDateTime to);

    @Modifying
    @Query("delete from UserLoginHistoryEntity h where h.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);
}
