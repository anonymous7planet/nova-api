package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : SurveyQuestionRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface SurveyQuestionRepository extends JpaRepository<SurveyQuestionEntity, Long> {

    /** 회원에게 묻는 순서대로 */
    @Query("""
            select q from SurveyQuestionEntity q
            where (:category is null or q.category = :category) and (:visible is null or q.visible = :visible)
            order by q.sortOrder, q.id
            """)
    Page<SurveyQuestionEntity> search(@Param("category") SurveyCategoryCode category, @Param("visible") YesNoCode visible, Pageable pageable);

    /** 문항이 없으면 0 */
    @Query("select coalesce(max(q.sortOrder), 0) from SurveyQuestionEntity q")
    int findLastOrder();
}
