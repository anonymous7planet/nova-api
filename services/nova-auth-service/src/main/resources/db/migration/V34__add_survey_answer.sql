-- 맞선 설문 답변 표 추가 (2026-12-25)
CREATE TABLE tb_survey_answer (
    answer_id   BIGINT NOT NULL AUTO_INCREMENT,
    user_id     BIGINT NOT NULL COMMENT '답변한 회원 ID',
    question_id BIGINT NOT NULL COMMENT '문항 번호',
    choice_no   INT    NOT NULL COMMENT '고른 보기 번호 (1부터)',
    survey_date DATE   NOT NULL COMMENT '설문 날짜. 한국 시간 13시에 바뀐다',
    created_by  BIGINT,
    created_at  DATETIME(6),
    modified_by BIGINT,
    modified_at DATETIME(6),
    PRIMARY KEY (answer_id),
    UNIQUE KEY uk_survey_answer_user_question (user_id, question_id),
    INDEX idx_survey_answer_user_date (user_id, survey_date),
    INDEX idx_survey_answer_question (question_id)
) COMMENT '맞선 설문 답변';
