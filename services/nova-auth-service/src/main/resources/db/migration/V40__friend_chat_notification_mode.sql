-- 친구·채팅·알림을 모드(친구찾기, 소개팅/맞선)별로 나눈다. 지금까지의 데이터는 모두 소개팅/맞선이다 (2026-12-26)
ALTER TABLE tb_friend_request
  ADD COLUMN mode_code varchar(20) NOT NULL DEFAULT 'DATING' COMMENT '모드 (FRIEND 친구찾기, DATING 소개팅/맞선)' AFTER friend_request_id,
  DROP INDEX uk_friend_request_users,
  ADD UNIQUE KEY uk_friend_request_users (requester_user_id, receiver_user_id, mode_code);

ALTER TABLE tb_chat_room
  ADD COLUMN mode_code varchar(20) NOT NULL DEFAULT 'DATING' COMMENT '모드 (FRIEND 친구찾기, DATING 소개팅/맞선)' AFTER chat_room_id,
  DROP INDEX uk_chat_room_users,
  ADD UNIQUE KEY uk_chat_room_users (user1_id, user2_id, mode_code);

-- 제재·문의·가입 승인 같은 계정 알림은 모드가 없다(NULL)
ALTER TABLE tb_user_notification
  ADD COLUMN mode_code varchar(20) NULL COMMENT '모드 (계정 알림은 NULL)' AFTER type_code;

UPDATE tb_user_notification SET mode_code = 'DATING' WHERE type_code IN ('FRIEND_REQUEST_RECEIVED', 'FRIEND_ACCEPTED', 'NEW_RECOMMENDATION');
