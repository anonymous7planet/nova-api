-- 회원 소개와 차단 표 추가 (2026-12-24)
CREATE TABLE tb_user_recommendation (
    recommendation_id BIGINT     NOT NULL AUTO_INCREMENT,
    user_id           BIGINT     NOT NULL COMMENT '소개를 받은 회원 ID',
    target_user_id    BIGINT     NOT NULL COMMENT '소개된 회원 ID',
    recommended_on    DATE       NOT NULL COMMENT '소개한 날 (한국 날짜)',
    sort_order        INT        NOT NULL COMMENT '노출 순서 (1부터)',
    total_score       INT        NOT NULL COMMENT '총점 (0~100)',
    hobby_score       INT        NOT NULL COMMENT '관심사 점수 (0~40)',
    age_score         INT        NOT NULL COMMENT '나이 점수 (0~25)',
    region_score      INT        NOT NULL COMMENT '사는 곳 점수 (0~20)',
    lifestyle_score   INT        NOT NULL COMMENT '생활 습관 점수 (0~15)',
    random_yn         VARCHAR(1) NOT NULL COMMENT '점수와 상관없이 뽑았는지 여부',
    viewed_at         DATETIME(6) COMMENT '프로필을 처음 본 일시',
    created_by        BIGINT,
    created_at        DATETIME(6),
    modified_by       BIGINT,
    modified_at       DATETIME(6),
    PRIMARY KEY (recommendation_id),
    UNIQUE KEY uk_user_recommendation_user_target (user_id, target_user_id),
    INDEX idx_user_recommendation_user_date (user_id, recommended_on),
    INDEX idx_user_recommendation_date_target (recommended_on, target_user_id)
) COMMENT '회원 소개';

CREATE TABLE tb_user_block (
    block_id       BIGINT NOT NULL AUTO_INCREMENT,
    user_id        BIGINT NOT NULL COMMENT '차단한 회원 ID',
    target_user_id BIGINT NOT NULL COMMENT '차단당한 회원 ID',
    created_by     BIGINT,
    created_at     DATETIME(6),
    modified_by    BIGINT,
    modified_at    DATETIME(6),
    PRIMARY KEY (block_id),
    UNIQUE KEY uk_user_block_user_target (user_id, target_user_id),
    INDEX idx_user_block_target (target_user_id)
) COMMENT '회원 차단';
