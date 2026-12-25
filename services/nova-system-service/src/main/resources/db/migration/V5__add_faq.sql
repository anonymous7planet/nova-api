-- 자주 묻는 질문(FAQ) 표 추가 (2026-12-25)
CREATE TABLE tb_faq (
    faq_id        BIGINT       NOT NULL AUTO_INCREMENT,
    site_code     VARCHAR(20)  NOT NULL COMMENT '노출할 사이트 (NOVA_APP, NOVA_WEB)',
    category_code VARCHAR(20)  NOT NULL COMMENT '분류 (SERVICE, ACCOUNT, MATCHING, SAFETY, OTHER)',
    question      VARCHAR(200) NOT NULL COMMENT '질문 (한국어)',
    question_en   VARCHAR(200) NOT NULL COMMENT '질문 (영어)',
    question_ja   VARCHAR(200) COMMENT '질문 (일본어)',
    question_zh   VARCHAR(200) COMMENT '질문 (중국어)',
    answer        TEXT         NOT NULL COMMENT '답변 (한국어)',
    answer_en     TEXT         NOT NULL COMMENT '답변 (영어)',
    answer_ja     TEXT COMMENT '답변 (일본어)',
    answer_zh     TEXT COMMENT '답변 (중국어)',
    sort_order    INT          NOT NULL COMMENT '순서 (작은 수가 먼저)',
    visible_yn    VARCHAR(1)   NOT NULL COMMENT '공개 여부 (Y/N)',
    created_by    BIGINT,
    created_at    DATETIME(6),
    modified_by   BIGINT,
    modified_at   DATETIME(6),
    PRIMARY KEY (faq_id),
    INDEX idx_faq_site_visible_sort (site_code, visible_yn, sort_order)
) COMMENT '자주 묻는 질문(FAQ)';
