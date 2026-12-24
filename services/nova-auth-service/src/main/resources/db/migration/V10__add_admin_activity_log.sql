-- 관리자 활동 기록 표 추가 (2026-12-24)
-- 추가만 한다 (수정·삭제 API 없음). 비밀번호·토큰·회원 찾기에 입력한 이메일·휴대폰은 저장하지 않는다.
CREATE TABLE tb_admin_activity_log (
  id bigint NOT NULL AUTO_INCREMENT,
  occurred_at datetime(6) NOT NULL COMMENT '일시',
  admin_uuid varchar(40) DEFAULT NULL COMMENT '관리자 uuid (없는 아이디로 로그인을 시도하면 NULL)',
  admin_login_id varchar(20) DEFAULT NULL COMMENT '관리자 아이디 (그때의 값)',
  admin_role varchar(20) DEFAULT NULL COMMENT '관리자 권한 (그때의 값)',
  action varchar(50) NOT NULL COMMENT '한 일 코드',
  action_name varchar(100) NOT NULL COMMENT '한 일 이름 (그때의 값)',
  target varchar(40) DEFAULT NULL COMMENT '대상 (회원 uuid 또는 관리자 아이디)',
  reason varchar(200) DEFAULT NULL COMMENT '사유',
  changes varchar(2000) DEFAULT NULL COMMENT '바꾸기 전/후 값 (JSON 배열)',
  http_method varchar(10) NOT NULL COMMENT 'HTTP 메서드',
  path varchar(300) NOT NULL COMMENT '주소 (물음표 뒤 조건은 빼고 저장)',
  http_status int NOT NULL COMMENT '응답 상태',
  error_code varchar(30) DEFAULT NULL COMMENT '실패했을 때의 오류 코드',
  ip_address varchar(45) DEFAULT NULL COMMENT '접속 IP',
  PRIMARY KEY (id),
  KEY idx_admin_activity_occurred_at (occurred_at),
  KEY idx_admin_activity_login_id (admin_login_id, id),
  KEY idx_admin_activity_action (action, id),
  KEY idx_admin_activity_target (target, id)
) COMMENT '관리자 활동 기록';
