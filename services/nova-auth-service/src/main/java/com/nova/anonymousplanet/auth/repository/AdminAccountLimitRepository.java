package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.AdminAccountLimitEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : AdminAccountLimitRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 권한별 인원 제한 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface AdminAccountLimitRepository extends JpaRepository<AdminAccountLimitEntity, Long> {

    /** 제한 줄을 잠그고 읽는다 (SELECT ... FOR UPDATE). 트랜잭션이 끝날 때까지 다른 관리자 추가는 여기서 기다린다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from AdminAccountLimitEntity l where l.id = 1")
    Optional<AdminAccountLimitEntity> findForUpdate();
}
