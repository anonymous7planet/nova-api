-- 담당자(assignee)와 지금 심사를 연 사람(viewer)을 나눈다 (#268). 지금까지의 assignee 는 '연 사람'이었다
ALTER TABLE tb_member_application
    ADD COLUMN viewer_id BIGINT      DEFAULT NULL COMMENT '지금 심사 화면을 연 관리자',
    ADD COLUMN viewed_at DATETIME(6) DEFAULT NULL COMMENT '심사 화면을 연 시각 (30분 잠금)';

UPDATE tb_member_application SET viewer_id = assignee_id, viewed_at = assigned_at, assignee_id = NULL, assigned_at = NULL;
