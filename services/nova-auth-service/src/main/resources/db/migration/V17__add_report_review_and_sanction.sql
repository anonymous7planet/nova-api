-- 신고 이중 확인과 점수제 제재 (2026-12-25)
ALTER TABLE tb_user
    ADD COLUMN suspended_until DATETIME(6) DEFAULT NULL COMMENT '이용 정지가 끝나는 일시 (NULL 이면 관리자가 풀 때까지)' AFTER suspended_at;

ALTER TABLE tb_user_report MODIFY COLUMN handled_memo VARCHAR(1000) COMMENT '1차 검토의 판단 근거';
ALTER TABLE tb_user_report ADD COLUMN violation_code VARCHAR(20) COMMENT '1차 검토에서 정한 위반 항목';
ALTER TABLE tb_user_report ADD COLUMN violation_points INT COMMENT '위반 점수 (같은 사건이면 0)';
ALTER TABLE tb_user_report ADD COLUMN same_incident_report_id BIGINT COMMENT '같은 사건으로 먼저 확정한 신고 번호';
ALTER TABLE tb_user_report ADD COLUMN confirmed_memo VARCHAR(1000) COMMENT '2차 확인 의견 (돌려보낸 이유 포함)';
ALTER TABLE tb_user_report ADD COLUMN confirmed_by BIGINT COMMENT '2차 확인한 관리자 ID';
ALTER TABLE tb_user_report ADD COLUMN confirmed_at DATETIME(6) COMMENT '2차 확인 일시';

CREATE TABLE tb_user_sanction (
    sanction_id    BIGINT      NOT NULL AUTO_INCREMENT,
    user_id        BIGINT      NOT NULL COMMENT '제재받은 회원 ID',
    report_id      BIGINT      NOT NULL COMMENT '근거가 된 신고 번호',
    violation_code VARCHAR(20) NOT NULL COMMENT '위반 항목',
    points         INT         NOT NULL COMMENT '위반 점수',
    total_points   INT         NOT NULL COMMENT '이 제재까지 더한 최근 1년 점수',
    type_code      VARCHAR(20) NOT NULL COMMENT '제재 종류 (WARNING, SUSPENSION, PERMANENT_REVIEW, PERMANENT)',
    started_at     DATETIME(6) NOT NULL COMMENT '제재 시작 일시',
    ends_at        DATETIME(6) COMMENT '정지 종료 일시 (경고·영구 정지는 NULL)',
    permanent_at   DATETIME(6) COMMENT '영구 정지 결정 일시',
    cancelled_at   DATETIME(6) COMMENT '제재 취소 일시',
    cancelled_by   BIGINT COMMENT '제재를 취소한 관리자 ID',
    cancel_reason  VARCHAR(200) COMMENT '제재 취소 사유',
    created_by     BIGINT,
    created_at     DATETIME(6),
    modified_by    BIGINT,
    modified_at    DATETIME(6),
    PRIMARY KEY (sanction_id),
    UNIQUE KEY uk_user_sanction_report (report_id),
    INDEX idx_user_sanction_user (user_id, started_at)
) COMMENT '회원 제재';
