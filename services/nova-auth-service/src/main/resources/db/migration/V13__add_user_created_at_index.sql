-- 가입일 인덱스 추가 (2026-12-24)
-- 오늘 가입자 수와 일별 가입 추이를 셀 때 회원 전체를 읽지 않게 한다.
CREATE INDEX idx_user_created_at ON tb_user (created_at);
