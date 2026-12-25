package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.InquiryFileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : InquiryFileRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 문의 첨부 파일 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface InquiryFileRepository extends JpaRepository<InquiryFileEntity, Long> {

    /** 문의의 파일 (올린 순서) */
    List<InquiryFileEntity> findByInquiryIdOrderByIdAsc(Long inquiryId);

    Optional<InquiryFileEntity> findByIdAndInquiryId(Long id, Long inquiryId);
}
