-- 친구찾기와 소개팅/맞선 모드를 따로 켜고 끈다. 소개팅 코드는 FRIEND 에서 DATE 로 바꾼다 (2026-12-26)
ALTER TABLE tb_user_profile
  ADD COLUMN friend_enabled_yn varchar(1) NOT NULL DEFAULT 'N' COMMENT '친구찾기 모드 사용 여부',
  ADD COLUMN dating_enabled_yn varchar(1) NOT NULL DEFAULT 'N' COMMENT '소개팅/맞선 모드 사용 여부',
  MODIFY COLUMN service_mode_code varchar(20) NOT NULL DEFAULT 'NONE' COMMENT '서비스 이용 단계 (소개팅, 맞선 등)';

UPDATE tb_user_profile SET service_mode_code = 'DATE' WHERE service_mode_code = 'FRIEND';
UPDATE tb_user_profile SET selected_mode = 'DATE' WHERE selected_mode = 'FRIEND';

-- 기존 회원은 소개팅/맞선만 켜진 상태로 시작한다. 이성만 소개하므로 성별이 남성·여성인 회원만
UPDATE tb_user_profile SET dating_enabled_yn = 'Y' WHERE gender IN ('M', 'F');
