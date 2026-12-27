-- 가입할 때 닉네임·사진·관심사만 받고 키는 소개팅/맞선을 켤 때 받는다 (2026-12-27)
ALTER TABLE tb_user_profile
  MODIFY COLUMN height decimal(5,2) DEFAULT NULL COMMENT '키(cm)';

-- 개인정보를 지운 회원은 전에 0 을 넣어 두었다
UPDATE tb_user_profile SET height = NULL WHERE height = 0;

-- 가입은 남성·여성만 받으므로 "기타" 정원이 필요 없다
ALTER TABLE tb_signup_limit
  DROP COLUMN max_other;
