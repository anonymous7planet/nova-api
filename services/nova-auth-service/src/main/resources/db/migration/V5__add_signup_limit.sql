-- 가입 인원 제한 표 추가 (2026-12-24)
-- 한 줄(id = 1)만 쓴다. 빈 값(NULL)은 제한 없음. 가입할 때 이 줄을 잠가 한 명씩 세므로 동시에 가입해도 정원을 넘지 않는다.
CREATE TABLE tb_signup_limit (
  id bigint NOT NULL,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  max_male int DEFAULT NULL COMMENT '남성 정원 (NULL: 제한 없음)',
  max_female int DEFAULT NULL COMMENT '여성 정원 (NULL: 제한 없음)',
  max_other int DEFAULT NULL COMMENT '성별 기타 정원 (NULL: 제한 없음)',
  max_daily int DEFAULT NULL COMMENT '하루 가입자 수 (NULL: 제한 없음)',
  PRIMARY KEY (id)
) COMMENT '가입 인원 제한';

INSERT INTO tb_signup_limit (id, created_at, modified_at) VALUES (1, NOW(6), NOW(6));
