-- 비밀번호 변경 필요 여부 추가 (2026-12-24)
-- 자동으로 만든 초기 비밀번호를 쓰는 관리자만 Y 다. 이미 있는 계정은 모두 N 으로 시작한다.
ALTER TABLE tb_user
  ADD COLUMN password_change_required_yn varchar(1) NOT NULL DEFAULT 'N' COMMENT '비밀번호 변경 필요 여부 (초기 비밀번호 사용 중)' AFTER password;
