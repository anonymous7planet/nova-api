package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.entity.GuestInquiryEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : GuestInquiryRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 1:1 문의 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface GuestInquiryRepository extends JpaRepository<GuestInquiryEntity, Long> {

    /** 관리자 목록. 답변하지 않은 것이 오래 기다린 순서로 먼저 나오고, 그 뒤에 답변한 것이 최근 순서로 나온다 */
    @Query("""
            select i from GuestInquiryEntity i
            where (:answered is null or (:answered = true and i.answeredAt is not null) or (:answered = false and i.answeredAt is null))
              and (:category is null or i.category = :category)
              and (:from is null or i.inquiredAt >= :from)
              and (:before is null or i.inquiredAt < :before)
            order by case when i.answeredAt is null then 0 else 1 end, case when i.answeredAt is null then i.id else -i.id end
            """)
    Page<GuestInquiryEntity> search(@Param("answered") Boolean answered, @Param("category") GuestInquiryCategoryCode category,
                                    @Param("from") LocalDateTime from, @Param("before") LocalDateTime before, Pageable pageable);

    Optional<GuestInquiryEntity> findByInquiryNo(String inquiryNo);

    long countByAnsweredAtIsNull();

    /** 답변용. 두 관리자가 동시에 답하면 뒤에 온 쪽이 기다렸다가 이미 답변된 것을 보게 한다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from GuestInquiryEntity i where i.id = :inquiryId")
    Optional<GuestInquiryEntity> findForAnswer(@Param("inquiryId") Long inquiryId);

    /** 답변한 지 오래된 문의를 지운다. 답변하지 않은 것은 지우지 않는다 */
    @Transactional
    @Modifying
    @Query("delete from GuestInquiryEntity i where i.answeredAt < :before")
    int deleteAnsweredBefore(@Param("before") LocalDateTime before);
}
