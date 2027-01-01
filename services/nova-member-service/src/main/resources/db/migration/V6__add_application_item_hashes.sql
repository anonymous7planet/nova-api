-- 다시 신청했을 때 바뀐 항목을 보여 주려고, 반려할 때의 항목별 해시를 남긴다 (#260). 값 자체는 저장하지 않는다
ALTER TABLE tb_member_application
    ADD COLUMN item_hashes VARCHAR(1000) DEFAULT NULL COMMENT '반려할 때의 항목별 해시';
