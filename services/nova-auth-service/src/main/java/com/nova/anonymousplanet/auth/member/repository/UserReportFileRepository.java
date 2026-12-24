package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserReportFileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserReportFileRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 신고 첨부 파일 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserReportFileRepository extends JpaRepository<UserReportFileEntity, Long> {

    /** 신고의 파일 (올린 순서) */
    List<UserReportFileEntity> findByReportIdOrderByIdAsc(Long reportId);

    Optional<UserReportFileEntity> findByIdAndReportId(Long id, Long reportId);
}
