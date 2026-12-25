-- 가입 승인제 (2026-12-25)
-- 처음에는 꺼져 있어(N) 지금처럼 가입하면 바로 정상 회원이 된다. 이미 가입한 회원은 바뀌지 않는다.
ALTER TABLE tb_signup_limit
  ADD COLUMN approval_required_yn varchar(1) NOT NULL DEFAULT 'N' COMMENT '가입 승인제 사용 여부 (Y: 관리자가 승인해야 이용)';

ALTER TABLE tb_user_profile
  ADD COLUMN rejected_reason varchar(200) DEFAULT NULL COMMENT '가입 반려 사유 (반려 중일 때만)',
  ADD COLUMN rejected_at datetime(6) DEFAULT NULL COMMENT '가입 반려 일시 (반려 중일 때만)';
