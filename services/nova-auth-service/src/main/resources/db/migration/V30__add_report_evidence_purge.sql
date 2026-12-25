-- 신고 증거의 보관 기간이 지나 지운 일시 (2026-12-25)
ALTER TABLE tb_user_report
    ADD COLUMN evidence_purged_at DATETIME(6) COMMENT '신고 내용과 증거를 지운 일시 (보관 기간이 지남)';
