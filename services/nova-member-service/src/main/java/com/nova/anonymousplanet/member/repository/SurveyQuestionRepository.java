package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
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
            where (:category is null or q.category = :category) and (:visible is null or q.visible = :visible) and (:type is null or q.type = :type)
            order by q.sortOrder, q.id
            """)
    Page<SurveyQuestionEntity> search(@Param("category") SurveyCategoryCode category, @Param("visible") YesNoCode visible,
                                      @Param("type") com.nova.anonymousplanet.member.constant.SurveyTypeCode type, Pageable pageable);

    /** 이 회원에게 물을 문항. 공개한 것 중 아직 답하지 않은 것을 순서대로 */
    @Query("""
            select q from SurveyQuestionEntity q
            where q.visible = :visible
              and not exists (select 1 from SurveyAnswerEntity a where a.userId = :userId and a.questionId = q.id)
            order by q.sortOrder, q.id
            """)
    List<SurveyQuestionEntity> findUnanswered(@Param("userId") Long userId, @Param("visible") YesNoCode visible, Limit limit);

    /** 이 회원에게 다시 물을 문항. 공개한 것 중 이 날짜까지 답한 것을 오래된 답부터 */
    @Query("""
            select q from SurveyQuestionEntity q join SurveyAnswerEntity a on a.questionId = q.id
            where a.userId = :userId and a.surveyDate <= :answeredUntil and q.visible = :visible
            order by a.surveyDate, q.sortOrder, q.id
            """)
    List<SurveyQuestionEntity> findOutdated(@Param("userId") Long userId, @Param("answeredUntil") LocalDate answeredUntil,
                                            @Param("visible") YesNoCode visible, Limit limit);

    /** 답변하는 동안 문항이 바뀌지 않게 한다. 다른 회원의 답변은 막지 않는다 */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select q from SurveyQuestionEntity q where q.id in :questionIds order by q.id")
    List<SurveyQuestionEntity> lockForAnswer(@Param("questionIds") Collection<Long> questionIds);

    /** 수정용. 처리 중인 답변이 있으면 끝나기를 기다린다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from SurveyQuestionEntity q where q.id = :questionId")
    Optional<SurveyQuestionEntity> findForUpdate(@Param("questionId") Long questionId);

    /** 문항이 없으면 0 */
    @Query("select coalesce(max(q.sortOrder), 0) from SurveyQuestionEntity q")
    int findLastOrder();
}
