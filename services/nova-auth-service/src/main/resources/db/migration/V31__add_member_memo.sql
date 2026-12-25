-- 회원 운영 메모 표 추가 (2026-12-25). 관리자끼리만 본다
CREATE TABLE tb_member_memo (
    memo_id     BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL COMMENT '메모 대상 회원 ID',
    content     TEXT        NOT NULL COMMENT '내용 (암호화)',
    written_by  BIGINT      NOT NULL COMMENT '쓴 관리자 ID',
    written_at  DATETIME(6) NOT NULL COMMENT '쓴 일시',
    created_by  BIGINT,
    created_at  DATETIME(6),
    modified_by BIGINT,
    modified_at DATETIME(6),
    PRIMARY KEY (memo_id),
    INDEX idx_member_memo_user (user_id)
) COMMENT '회원 운영 메모';
