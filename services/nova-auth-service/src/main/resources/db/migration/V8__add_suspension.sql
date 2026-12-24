-- 이용 정지 사유·일시 추가 (2026-12-24)
-- 지금 정지 중인 계정에만 값이 있다. 정지를 풀면 비운다.
ALTER TABLE tb_user
  ADD COLUMN suspended_reason varchar(200) DEFAULT NULL COMMENT '이용 정지 사유 (정지 중일 때만)' AFTER status_code,
  ADD COLUMN suspended_at datetime(6) DEFAULT NULL COMMENT '이용 정지 일시 (정지 중일 때만)' AFTER suspended_reason;
