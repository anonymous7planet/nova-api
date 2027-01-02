-- 매칭 통계를 소개팅·맞선으로 나누려고 소개·요청할 때의 서비스를 남긴다. 이전 기록은 지금 서비스로 채운다
ALTER TABLE tb_user_recommendation ADD COLUMN service_mode_code VARCHAR(10) NULL COMMENT '소개할 때의 서비스 (DATE, MATCH)';
ALTER TABLE tb_friend_request ADD COLUMN service_mode_code VARCHAR(10) NULL COMMENT '요청할 때의 서비스 (DATE, MATCH). 친구찾기는 비어 있음';
UPDATE tb_user_recommendation r JOIN tb_user_profile p ON p.user_id = r.user_id
SET r.service_mode_code = p.service_mode_code WHERE p.service_mode_code IN ('DATE', 'MATCH');
UPDATE tb_friend_request f JOIN tb_user_profile p ON p.user_id = f.requester_user_id
SET f.service_mode_code = p.service_mode_code WHERE f.mode_code = 'DATING' AND p.service_mode_code IN ('DATE', 'MATCH');
