package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.InquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.entity.InquiryEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : InquiryRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface InquiryRepository extends JpaRepository<InquiryEntity, Long> {

    String SELECT_ROW = """
            select new com.nova.anonymousplanet.auth.member.repository.InquiryRepository$Row(
                i, member.uuid, profile.nickname, member.status, operator.loginId)
            from InquiryEntity i
            join UserEntity member on member.id = i.userId
            left join UserProfileEntity profile on profile.user.id = i.userId
            left join UserEntity operator on operator.id = i.answeredBy
            """;

    String CONDITION = """
            where (:answered is null or (:answered = true and i.answeredAt is not null) or (:answered = false and i.answeredAt is null))
              and (:category is null or i.category = :category)
              and (:from is null or i.inquiredAt >= :from)
              and (:before is null or i.inquiredAt < :before)
            """;

    /** 관리자 목록. 답변하지 않은 것이 오래 기다린 순서로 먼저 나오고, 그 뒤에 답변한 것이 최근 순서로 나온다 */
    @Query(value = SELECT_ROW + CONDITION + """
             order by case when i.answeredAt is null then 0 else 1 end, case when i.answeredAt is null then i.id else -i.id end
            """,
            countQuery = "select count(i) from InquiryEntity i " + CONDITION)
    Page<Row> search(@Param("answered") Boolean answered, @Param("category") InquiryCategoryCode category,
                     @Param("from") LocalDateTime from, @Param("before") LocalDateTime before, Pageable pageable);

    @Query(SELECT_ROW + " where i.id = :inquiryId")
    Optional<Row> findRow(@Param("inquiryId") Long inquiryId);

    /** 내 문의 (최근 순) */
    Page<InquiryEntity> findByUserIdOrderByIdDesc(Long userId, Pageable pageable);

    Optional<InquiryEntity> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndInquiredAtGreaterThanEqual(Long userId, LocalDateTime from);

    long countByAnsweredAtIsNull();

    /** 답변용. 두 관리자가 동시에 답하면 뒤에 온 쪽이 기다렸다가 이미 답변된 것을 보게 한다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InquiryEntity i where i.id = :inquiryId")
    Optional<InquiryEntity> findForAnswer(@Param("inquiryId") Long inquiryId);

    /** 문의와 문의한 회원의 정보를 한 번에 읽은 것 */
    record Row(InquiryEntity inquiry, String userUuid, String nickname, UserStatusCode userStatus, String answeredByLoginId) {
    }
}
