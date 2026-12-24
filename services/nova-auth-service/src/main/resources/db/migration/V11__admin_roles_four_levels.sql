-- 관리자 권한 4단계: 최고관리자(ROLE_SYSTEM) > 관리자(ROLE_ADMIN) > 매니저(ROLE_MANAGER) > 분석가(ROLE_ANALYST) (2026-12-24)
-- 지금까지는 ROLE_ADMIN 이 최고관리자였으므로 그 계정을 모두 옮긴다. 옮긴 계정은 다시 로그인해야 새 권한이 토큰에 들어간다.
UPDATE tb_user SET role_code = 'ROLE_SYSTEM' WHERE role_code = 'ROLE_ADMIN';

ALTER TABLE tb_admin_account_limit
  ADD COLUMN max_system int NOT NULL DEFAULT 10 COMMENT '최고관리자 최대 인원 (1~10, 제한을 없앨 수 없음)' AFTER modified_at,
  ADD COLUMN max_analyst int DEFAULT NULL COMMENT 'ANALYST 최대 인원 (NULL: 제한 없음)' AFTER max_manager;

-- 예전 ADMIN 제한은 최고관리자 제한으로 옮기고(10명까지), 직접 정한 MANAGER 제한은 그대로 둔다. (SET 은 적은 순서대로 계산된다)
UPDATE tb_admin_account_limit
SET max_system = LEAST(COALESCE(max_admin, 10), 10), max_admin = 20, max_manager = COALESCE(max_manager, 30), max_analyst = 10
WHERE id = 1;
