-- 두 모드 중 하나는 켜 둔다. 이미 둘 다 끈 회원은 친구찾기를 켠다 (2026-12-26)
UPDATE tb_user_profile SET friend_enabled_yn = 'Y' WHERE friend_enabled_yn = 'N' AND dating_enabled_yn = 'N';
