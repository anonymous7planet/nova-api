-- 관리자 로그인 아이디 추가 (2026-12-24)
-- 관리자만 쓴다. 일반 회원은 비워 둔다 (NULL 은 여러 명이어도 중복이 아니다).
ALTER TABLE tb_user
  ADD COLUMN login_id varchar(20) DEFAULT NULL COMMENT '관리자 로그인 아이디 (소문자, 일반 회원은 NULL)' AFTER user_uuid,
  ADD UNIQUE KEY uk_user_login_id (login_id);
