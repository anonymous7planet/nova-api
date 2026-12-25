-- 맞선 설문 문항 표 추가 (2026-12-25)
CREATE TABLE tb_survey_question (
    question_id   BIGINT        NOT NULL AUTO_INCREMENT,
    category_code VARCHAR(20)   NOT NULL COMMENT '분류 (MARRIAGE, DATING, MONEY 등)',
    question      VARCHAR(200)  NOT NULL COMMENT '질문 (한국어)',
    question_en   VARCHAR(200)  NOT NULL COMMENT '질문 (영어)',
    question_ja   VARCHAR(200) COMMENT '질문 (일본어)',
    question_zh   VARCHAR(200) COMMENT '질문 (중국어)',
    choices       VARCHAR(4000) NOT NULL COMMENT '보기 2~4개 (JSON). 보기 번호는 1부터 차례대로',
    sort_order    INT           NOT NULL COMMENT '묻는 순서 (작은 수가 먼저)',
    visible_yn    VARCHAR(1)    NOT NULL COMMENT '공개 여부 (Y/N)',
    created_by    BIGINT,
    created_at    DATETIME(6),
    modified_by   BIGINT,
    modified_at   DATETIME(6),
    PRIMARY KEY (question_id),
    INDEX idx_survey_question_order (sort_order, question_id)
) COMMENT '맞선 설문 문항';
