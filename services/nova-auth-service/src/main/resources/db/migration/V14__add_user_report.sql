-- 회원 신고 표 추가 (2026-12-24)
CREATE TABLE tb_user_report (
    report_id        BIGINT       NOT NULL AUTO_INCREMENT,
    reporter_user_id BIGINT       NOT NULL COMMENT '신고한 회원 ID',
    reported_user_id BIGINT       NOT NULL COMMENT '신고당한 회원 ID',
    reason_code      VARCHAR(20)  NOT NULL COMMENT '신고 사유',
    description      VARCHAR(1000) COMMENT '신고 내용',
    status_code      VARCHAR(20)  NOT NULL COMMENT '처리 상태 (RECEIVED, ACCEPTED, REJECTED)',
    open_key         VARCHAR(50) COMMENT '처리 전 중복 신고 방지 (처리하면 NULL)',
    handled_memo     VARCHAR(200) COMMENT '처리 메모',
    handled_by       BIGINT COMMENT '처리한 관리자 ID',
    handled_at       DATETIME(6) COMMENT '처리 일시',
    created_by       BIGINT,
    created_at       DATETIME(6),
    modified_by      BIGINT,
    modified_at      DATETIME(6),
    PRIMARY KEY (report_id),
    UNIQUE KEY uk_user_report_open_key (open_key),
    INDEX idx_user_report_status (status_code),
    INDEX idx_user_report_reported (reported_user_id)
) COMMENT '회원 신고';
