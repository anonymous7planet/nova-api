-- 회원이 고른 서비스 (2026-12-25)
-- 서비스 모드는 나이로 정하고, 둘 다 쓸 수 있는 나이만 이 값을 따른다. 기존 회원은 서버가 시작될 때 나이에 맞게 옮긴다
ALTER TABLE tb_user_profile
    ADD COLUMN selected_mode VARCHAR(20) COMMENT '회원이 고른 서비스 (고르지 않았으면 NULL)';
