package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : SurveyAnswerRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 답변 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface SurveyAnswerRepository extends JpaRepository<SurveyAnswerEntity, Long> {

    boolean existsByUserIdAndSurveyDate(Long userId, LocalDate surveyDate);

    boolean existsByQuestionId(Long questionId);

    List<SurveyAnswerEntity> findByUserIdAndQuestionIdIn(Long userId, Collection<Long> questionIds);

    /** 이 문항들의 보기별 답변 수. 아무도 고르지 않은 보기는 나오지 않는다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.SurveyAnswerRepository$ChoiceCount(a.questionId, a.choiceNo, count(a))
            from SurveyAnswerEntity a where a.questionId in :questionIds group by a.questionId, a.choiceNo
            """)
    List<ChoiceCount> countChoices(@Param("questionIds") Collection<Long> questionIds);

    /** 주관식 답. 누가 먼저 답했는지 드러나지 않게 글자 순서로 돌려준다 */
    @Query(value = "select a.answerText from SurveyAnswerEntity a where a.questionId = :questionId and a.answerText is not null order by a.answerText, a.id",
            countQuery = "select count(a) from SurveyAnswerEntity a where a.questionId = :questionId and a.answerText is not null")
    Page<String> findTexts(@Param("questionId") Long questionId, Pageable pageable);

    /** 이 중에서 답변이 있는 문항 번호 */
    @Query("select distinct a.questionId from SurveyAnswerEntity a where a.questionId in :questionIds")
    Set<Long> findAnsweredQuestionIds(@Param("questionIds") Collection<Long> questionIds);

    /** 내 답변. 최근 것부터 */
    @Query(value = """
            select new com.nova.anonymousplanet.member.repository.SurveyAnswerRepository$Row(a, q)
            from SurveyAnswerEntity a join SurveyQuestionEntity q on q.id = a.questionId
            where a.userId = :userId order by a.surveyDate desc, a.id desc
            """, countQuery = "select count(a) from SurveyAnswerEntity a where a.userId = :userId")
    Page<Row> findMine(@Param("userId") Long userId, Pageable pageable);

    /** 내가 답한 객관식 문항과 답. 주관식은 점수에 쓰지 않는다 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.SurveyAnswerRepository$Row(a, q)
            from SurveyAnswerEntity a join SurveyQuestionEntity q on q.id = a.questionId
            where a.userId = :userId and a.choiceNo is not null
            """)
    List<Row> findAllMine(@Param("userId") Long userId);

    /** 이 회원들의 답변 중 나도 답한 문항만 */
    @Query("""
            select new com.nova.anonymousplanet.member.repository.SurveyAnswerRepository$Choice(a.userId, a.questionId, a.choiceNo)
            from SurveyAnswerEntity a
            where a.userId in :userIds and a.choiceNo is not null and a.questionId in (select m.questionId from SurveyAnswerEntity m where m.userId = :userId)
            """)
    List<Choice> findShared(@Param("userId") Long userId, @Param("userIds") Collection<Long> userIds);

    record ChoiceCount(Long questionId, Integer choiceNo, long count) {
    }

    record Choice(Long userId, Long questionId, Integer choiceNo) {
    }

    record Row(SurveyAnswerEntity answer, SurveyQuestionEntity question) {
    }

    List<SurveyAnswerEntity> findByUserIdOrderByIdDesc(Long userId);
}
