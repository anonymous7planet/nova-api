-- 회원 코드가 계정 표(tb_user, tb_user_privacy)를 직접 읽지 않도록, 조회에 쓰는 계정 값을 프로필에 복사해 둔다 (2026-12-27)
-- 원본은 계정 표다. 계정이 바뀌면 같은 트랜잭션에서 함께 바꾼다 (AccountEvent)
ALTER TABLE tb_user_profile
  ADD COLUMN user_uuid varchar(40) DEFAULT NULL COMMENT '외부 노출용 고유 식별값 (계정 사본)' AFTER user_id,
  ADD COLUMN account_status_code varchar(10) DEFAULT NULL COMMENT '계정 상태 (계정 사본)' AFTER user_uuid,
  ADD COLUMN last_login_at datetime(6) DEFAULT NULL COMMENT '마지막 로그인 일시 (계정 사본)' AFTER account_status_code,
  ADD COLUMN joined_at datetime(6) DEFAULT NULL COMMENT '가입 일시 (계정 사본)' AFTER last_login_at,
  ADD COLUMN withdrawn_at datetime(6) DEFAULT NULL COMMENT '탈퇴 일시 (계정 사본)' AFTER joined_at,
  ADD COLUMN report_count int NOT NULL DEFAULT 0 COMMENT '누적 신고 횟수 (계정 사본)' AFTER withdrawn_at,
  ADD COLUMN city varchar(255) DEFAULT NULL COMMENT '거주 시/도(암호화, 계정 사본). 개인정보를 지운 회원만 NULL' AFTER report_count,
  ADD COLUMN city_hash varchar(100) DEFAULT NULL COMMENT '거주 시/도 해시 (검색용, 계정 사본)' AFTER city,
  ADD COLUMN district varchar(255) DEFAULT NULL COMMENT '거주 구/군(암호화, 계정 사본)' AFTER city_hash;

UPDATE tb_user_profile p
  JOIN tb_user u ON u.user_id = p.user_id
  LEFT JOIN tb_user_privacy v ON v.user_id = p.user_id
SET p.user_uuid = u.user_uuid,
    p.account_status_code = u.status_code,
    p.last_login_at = u.last_login_at,
    p.joined_at = u.created_at,
    p.withdrawn_at = u.withdrawn_at,
    p.report_count = u.report_count,
    p.city = v.city,
    p.city_hash = v.city_hash,
    p.district = v.district;

ALTER TABLE tb_user_profile
  MODIFY COLUMN user_uuid varchar(40) NOT NULL COMMENT '외부 노출용 고유 식별값 (계정 사본)',
  MODIFY COLUMN account_status_code varchar(10) NOT NULL COMMENT '계정 상태 (계정 사본)',
  ADD UNIQUE KEY uk_user_profile_user_uuid (user_uuid),
  ADD KEY idx_user_profile_status (account_status_code),
  ADD KEY idx_user_profile_last_login (last_login_at),
  ADD KEY idx_user_profile_joined_at (joined_at),
  ADD KEY idx_user_profile_report_count (report_count),
  ADD KEY idx_user_profile_city_hash (city_hash);
