-- 소개팅은 승인받아야 켤 수 있다 (#199)
ALTER TABLE tb_user_profile
    ADD COLUMN dating_approved_at DATETIME(6) DEFAULT NULL COMMENT '소개팅 승인 일시',
    ADD COLUMN dating_ended_at    DATETIME(6) DEFAULT NULL COMMENT '소개팅을 끈 일시';

-- 이미 소개팅을 켠 회원은 승인받은 것으로 본다
UPDATE tb_user_profile SET dating_approved_at = NOW(6) WHERE dating_enabled_yn = 'Y' AND service_mode_code = 'DATE';
