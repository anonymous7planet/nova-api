-- 맞선 설문의 주관식 문항 (F-11). 주관식은 보기 없이 글로 답한다
ALTER TABLE tb_survey_question
    ADD COLUMN type_code VARCHAR(10) NOT NULL DEFAULT 'CHOICE' COMMENT '문항 유형 (CHOICE: 객관식, TEXT: 주관식)';

ALTER TABLE tb_survey_answer
    MODIFY COLUMN choice_no INT NULL COMMENT '고른 보기 번호 (1부터). 주관식이면 NULL',
    ADD COLUMN answer_text VARCHAR(200) NULL COMMENT '주관식 답. 객관식이면 NULL';
