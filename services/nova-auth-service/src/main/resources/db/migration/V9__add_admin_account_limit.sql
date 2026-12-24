-- 관리자 권한별 인원 제한 표 추가 (2026-12-24)
-- 한 줄(id = 1)만 쓴다. 빈 값(NULL)은 제한 없음. 관리자를 추가할 때 이 줄을 잠가 한 명씩 세므로 동시에 추가해도 제한을 넘지 않는다.
CREATE TABLE tb_admin_account_limit (
  id bigint NOT NULL,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  max_admin int DEFAULT NULL COMMENT 'ADMIN 최대 인원 (NULL: 제한 없음)',
  max_manager int DEFAULT NULL COMMENT 'MANAGER 최대 인원 (NULL: 제한 없음)',
  PRIMARY KEY (id)
) COMMENT '관리자 권한별 인원 제한';

INSERT INTO tb_admin_account_limit (id, created_at, modified_at) VALUES (1, NOW(6), NOW(6));
