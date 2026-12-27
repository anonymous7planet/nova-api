-- 가입을 계정 → 프로필 두 단계로 나눈다. 나이와 성별 정원을 계정을 만들 때 확인하므로 생년월일·성별을 계정에도 저장한다 (2026-12-27)
ALTER TABLE tb_user
  ADD COLUMN birth_date date DEFAULT NULL COMMENT '생년월일 (일반 회원만, 개인정보를 지우면 NULL)' AFTER role_code,
  ADD COLUMN gender varchar(1) DEFAULT NULL COMMENT '성별 (일반 회원만)' AFTER birth_date;

UPDATE tb_user u
  JOIN tb_user_profile p ON p.user_id = u.user_id
   SET u.birth_date = p.birthDate,
       u.gender = p.gender;
