-- 이상형 표 추가 (2026-12-25)
CREATE TABLE tb_user_ideal (
    user_id     BIGINT        NOT NULL COMMENT '회원 ID',
    preference  VARCHAR(4000) NOT NULL COMMENT '이상형 조건 (JSON)',
    created_by  BIGINT,
    created_at  DATETIME(6),
    modified_by BIGINT,
    modified_at DATETIME(6),
    PRIMARY KEY (user_id)
) COMMENT '이상형';
