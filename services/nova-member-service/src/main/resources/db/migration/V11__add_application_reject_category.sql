-- 반려 사유 분류 (#288). 전에 반려한 신청은 비어 있다
ALTER TABLE tb_member_application
    ADD COLUMN reject_category_code VARCHAR(30) DEFAULT NULL COMMENT '반려 사유 분류';
