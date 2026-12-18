-- nova-auth-service 첫 테이블 (Flyway)
-- 이미 실행된 파일은 고치지 않는다. 바꿀 것이 있으면 V2__설명.sql 처럼 새 파일을 추가한다.
-- 키 이름은 JPA 가 만들던 이름이다. 전에 JPA 로 만든 DB 와 새 DB 의 모양이 같도록 그대로 둔다.
-- (전에 JPA 로 만든 DB 의 tb_user.main_profile_image_id 는 엔티티에서 빠진 열이라 넣지 않는다)

-- 회원 (공통 계정)
CREATE TABLE tb_user (
  user_id bigint NOT NULL AUTO_INCREMENT,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  ci_hash varchar(100) DEFAULT NULL COMMENT 'CI 해시 (중복가입 방지용, 없을 수 있음)',
  email_hash varchar(100) NOT NULL COMMENT '이메일 해시 (검색/중복체크용)',
  active_yn varchar(1) NOT NULL COMMENT '계정 활성화 여부',
  location_agreed_yn varchar(1) NOT NULL COMMENT '위치기반 서비스 이용 동의 여부',
  marketing_agreed_yn varchar(1) NOT NULL COMMENT '마케팅 활용 동의 여부',
  privacy_agreed_yn varchar(1) NOT NULL COMMENT '개인정보 수집 및 이용 동의 여부',
  terms_agreed_yn varchar(1) NOT NULL COMMENT '서비스 이용약관 동의 여부',
  last_login_at datetime(6) DEFAULT NULL COMMENT '마지막 로그인 일시',
  login_provider varchar(10) NOT NULL COMMENT '로그인 제공자 (LOCAL, KAKAO, APPLE 등)',
  password varchar(300) DEFAULT NULL COMMENT '비밀번호 (BCrypt 암호화, 소셜로그인시 null 가능)',
  phone_number_hash varchar(100) NOT NULL COMMENT '전화번호 해시 (중복가입 방지용)',
  report_count int NOT NULL COMMENT '누적 신고 횟수',
  role_code varchar(20) NOT NULL COMMENT '권한 (USER, ADMIN 등)',
  status_code varchar(10) NOT NULL COMMENT '계정 상태 (정상, 대기, 정지 등)',
  user_uuid varchar(40) NOT NULL COMMENT '외부 노출용 고유 식별값',
  withdrawn_at datetime(6) DEFAULT NULL COMMENT '탈퇴 일시',
  PRIMARY KEY (user_id),
  UNIQUE KEY UK8677irot04xdhq7iffr0i6mmf (email_hash),
  UNIQUE KEY UKixxemkx3qoft2or0ynjdcft2l (phone_number_hash),
  UNIQUE KEY UKpbbbmeysjfvf5hgdoc9nh69j8 (user_uuid),
  UNIQUE KEY UK492xg9nt6wb58tnets709frl7 (ci_hash),
  KEY idx_user_uuid (user_uuid),
  KEY idx_user_email_hash (email_hash),
  KEY idx_user_phone_hash (phone_number_hash),
  KEY idx_user_last_login (last_login_at),
  KEY idx_user_status (status_code)
) COMMENT '회원 (공통 계정)';

-- 회원 개인정보 (암호화)
CREATE TABLE tb_user_privacy (
  user_id bigint NOT NULL,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  ci varchar(100) DEFAULT NULL COMMENT '전화번호 인증 CI (암호화, 없을 수 있음)',
  city varchar(255) NOT NULL COMMENT '거주 시/도(암호화)',
  district varchar(255) NOT NULL COMMENT '거주 구/군(암호화)',
  email varchar(100) NOT NULL COMMENT '이메일',
  name varchar(100) NOT NULL COMMENT '실명',
  phoneNumber varchar(100) NOT NULL COMMENT '전화번호',
  PRIMARY KEY (user_id),
  UNIQUE KEY UKe7axnuxl86mlb9qwelbus5695 (email),
  UNIQUE KEY UKb24htayyb5giti5xmg7grqvoj (phoneNumber),
  UNIQUE KEY UK9rkf9yy0lfbu4dysk7qqfs2ev (ci),
  CONSTRAINT FKd4v5g92yovstqsctr3v501k2p FOREIGN KEY (user_id) REFERENCES tb_user (user_id)
) COMMENT '회원 개인정보 (암호화)';

-- 회원 프로필 (예시 도메인)
CREATE TABLE tb_user_profile (
  user_id bigint NOT NULL,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  birthDate date DEFAULT NULL COMMENT '생년월일',
  bloodType varchar(3) DEFAULT NULL COMMENT '혈액형 (Rh+ / Rh- 포함)',
  drinkingAmount double DEFAULT NULL COMMENT '주량 (병/회)',
  drinkingType varchar(255) DEFAULT NULL COMMENT '선호 주종',
  educationLevel varchar(255) DEFAULT NULL COMMENT '최종 학력 수준',
  elementarySchool varchar(255) DEFAULT NULL COMMENT '출신 초등학교',
  gender varchar(1) DEFAULT NULL COMMENT '성별',
  height decimal(5,2) NOT NULL COMMENT '키(cm)',
  highSchool varchar(255) DEFAULT NULL COMMENT '출신 고등학교',
  isDrinker varchar(255) DEFAULT NULL COMMENT '음주 여부',
  isSmoker varchar(255) DEFAULT NULL COMMENT '흡연 여부',
  jobCategory varchar(255) DEFAULT NULL COMMENT '직업군',
  jobDetail varchar(255) DEFAULT NULL COMMENT '상세 직업/직장',
  major varchar(255) DEFAULT NULL COMMENT '전공',
  mbti varchar(4) DEFAULT NULL COMMENT 'MBTI',
  middleSchool varchar(255) DEFAULT NULL COMMENT '출신 중학교',
  religion varchar(255) DEFAULT NULL COMMENT '종교',
  smokeType varchar(255) DEFAULT NULL COMMENT '담배 종류',
  smokingAmount int DEFAULT NULL COMMENT '일일 흡연량 (개비)',
  university varchar(255) DEFAULT NULL COMMENT '출신 대학교',
  service_mode_code varchar(20) NOT NULL DEFAULT 'NONE' COMMENT '서비스 이용 단계 (친구모드, 맞선모드 등)',
  PRIMARY KEY (user_id),
  CONSTRAINT FKs0kmj8h3yp94qhy8s5xb9q86f FOREIGN KEY (user_id) REFERENCES tb_user (user_id)
) COMMENT '회원 프로필 (예시 도메인)';

-- 회원 자기소개 (예시 도메인)
CREATE TABLE tb_user_introduction (
  id bigint NOT NULL AUTO_INCREMENT,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  content varchar(1000) NOT NULL,
  title varchar(100) NOT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  KEY FK4kp24hahq8q8mc3wxlvbn01gy (user_id),
  CONSTRAINT FK4kp24hahq8q8mc3wxlvbn01gy FOREIGN KEY (user_id) REFERENCES tb_user (user_id)
) COMMENT '회원 자기소개 (예시 도메인)';

-- 회원 프로필 사진 (예시 도메인)
CREATE TABLE tb_profile_image (
  id bigint NOT NULL AUTO_INCREMENT,
  created_by bigint DEFAULT NULL,
  modified_by bigint DEFAULT NULL,
  created_at datetime(6) DEFAULT NULL,
  modified_at datetime(6) DEFAULT NULL,
  imageUrl varchar(255) NOT NULL COMMENT '이미지 URL',
  isMain varchar(1) NOT NULL COMMENT '대표 이미지 여부',
  sortOrder int NOT NULL COMMENT '노출 순서',
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  KEY FK1nvgxk1iwt50xh2pe56wk0l11 (user_id),
  CONSTRAINT FK1nvgxk1iwt50xh2pe56wk0l11 FOREIGN KEY (user_id) REFERENCES tb_user (user_id)
) COMMENT '회원 프로필 사진 (예시 도메인)';
