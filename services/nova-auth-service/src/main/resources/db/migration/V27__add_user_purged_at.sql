-- 탈퇴 회원의 개인정보를 지운 일시 추가 (2026-12-25)
ALTER TABLE tb_user ADD COLUMN purged_at DATETIME(6) DEFAULT NULL COMMENT '탈퇴 회원의 개인정보를 지운 일시' AFTER withdrawn_at;
