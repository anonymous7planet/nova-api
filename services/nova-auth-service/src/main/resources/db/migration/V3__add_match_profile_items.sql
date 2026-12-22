-- 맞선 프로필 항목 추가 (2026-12-22, 예시 도메인)
-- 기존 회원 행에는 값이 없으므로 새 칸은 모두 NULL 을 허용한다. 필수 여부는 가입 요청 검사(DTO)가 맡는다.
-- 닉네임은 중복될 수 없다. NULL 은 여러 개여도 되므로 기존 회원에게 문제가 없다.
ALTER TABLE tb_user_profile
  ADD COLUMN nickname varchar(20) DEFAULT NULL COMMENT '닉네임 (중복 불가)',
  ADD COLUMN body_type varchar(20) DEFAULT NULL COMMENT '체형',
  ADD COLUMN income_range varchar(20) DEFAULT NULL COMMENT '연소득 구간',
  ADD COLUMN marital_status varchar(20) DEFAULT NULL COMMENT '결혼 경험 (미혼, 돌싱)',
  ADD COLUMN has_children varchar(1) DEFAULT NULL COMMENT '자녀 유무 (Y/N)',
  ADD COLUMN marriage_plan varchar(20) DEFAULT NULL COMMENT '희망 결혼 시기',
  ADD COLUMN sibling_order varchar(20) DEFAULT NULL COMMENT '형제 관계',
  ADD UNIQUE KEY uk_user_profile_nickname (nickname);

-- 회원 관심사 (예시 도메인). 한 회원이 같은 관심사를 두 번 가질 수 없다.
CREATE TABLE tb_user_hobby (
  id bigint NOT NULL AUTO_INCREMENT,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  user_id bigint NOT NULL COMMENT '회원 ID',
  hobby_code varchar(20) NOT NULL COMMENT '관심사 코드 (HobbyCode)',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_hobby_user_code (user_id, hobby_code),
  CONSTRAINT fk_user_hobby_user FOREIGN KEY (user_id) REFERENCES tb_user (user_id)
) COMMENT='회원 관심사 (예시 도메인)';
