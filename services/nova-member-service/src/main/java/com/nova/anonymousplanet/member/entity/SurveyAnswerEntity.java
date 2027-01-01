package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : SurveyAnswerEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 답변. 한 문항에 한 번만 답하고 고칠 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_survey_answer",
        uniqueConstraints = @UniqueConstraint(name = "uk_survey_answer_user_question", columnNames = {"user_id", "question_id"}),
        indexes = {@Index(name = "idx_survey_answer_user_date", columnList = "user_id, survey_date"),
                @Index(name = "idx_survey_answer_question", columnList = "question_id")})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SurveyAnswerEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "answer_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "답변한 회원 ID")
    private Long userId;

    @Column(name = "question_id", nullable = false, updatable = false, comment = "문항 번호")
    private Long questionId;

    @Column(name = "choice_no", comment = "고른 보기 번호 (1부터). 주관식이면 없다")
    private Integer choiceNo;

    @Column(name = "answer_text", length = 200, comment = "주관식 답")
    private String answerText;

    @Column(name = "survey_date", nullable = false, comment = "설문 날짜. 한국 시간 13시에 바뀐다")
    private LocalDate surveyDate;

    public static SurveyAnswerEntity create(Long userId, Long questionId, Integer choiceNo, String answerText, LocalDate surveyDate) {
        SurveyAnswerEntity answer = new SurveyAnswerEntity();
        answer.userId = userId;
        answer.questionId = questionId;
        answer.choiceNo = choiceNo;
        answer.answerText = answerText;
        answer.surveyDate = surveyDate;
        return answer;
    }

    /** 다시 물어 새로 답했다. 예전 답은 남기지 않는다 */
    public void answerAgain(Integer choiceNo, String answerText, LocalDate surveyDate) {
        this.choiceNo = choiceNo;
        this.answerText = answerText;
        this.surveyDate = surveyDate;
    }
}
