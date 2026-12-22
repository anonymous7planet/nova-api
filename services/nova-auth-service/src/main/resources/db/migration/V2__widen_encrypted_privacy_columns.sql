-- 암호화해서 저장하는 개인정보 칸 넓히기 (2026-12-22)
-- AES-256-GCM + Base64 로 저장하면 평문보다 약 1.4배 + 40자 길어진다.
-- 100자 칸에는 평문 47바이트까지만 들어가서, 본인인증 CI(88자)나 48바이트가 넘는 이메일은 저장할 수 없었다(500).
-- 512자면 평문 356바이트까지 들어간다. (이메일 254자, 이름 한글 50자 등 요청 검사 한도보다 넉넉하다)
-- 칸 설명(COMMENT)이 지워지지 않도록 V1 과 같은 설명을 다시 적는다.
ALTER TABLE tb_user_privacy
  MODIFY ci varchar(512) DEFAULT NULL COMMENT '전화번호 인증 CI (암호화, 없을 수 있음)',
  MODIFY email varchar(512) NOT NULL COMMENT '이메일',
  MODIFY name varchar(512) NOT NULL COMMENT '실명',
  MODIFY phoneNumber varchar(512) NOT NULL COMMENT '전화번호';
