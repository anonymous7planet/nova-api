-- 맞선 신청·승인 (#192). 지금 맞선을 쓰는 회원은 승인된 것으로 둔다
ALTER TABLE tb_user_profile
    ADD COLUMN match_approved_at DATETIME(6) DEFAULT NULL COMMENT '맞선 승인 일시';

UPDATE tb_user_profile SET match_approved_at = NOW(6) WHERE dating_enabled_yn = 'Y' AND service_mode_code = 'MATCH';
