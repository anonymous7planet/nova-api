-- 소개팅·맞선 대화 14일 종료 (#238). 지금 있는 방은 이 시각부터 센다
ALTER TABLE tb_chat_room
    ADD COLUMN user1_spoke_at DATETIME(6) DEFAULT NULL COMMENT 'user1 이 마지막으로 보낸 일시 (다시 친구가 되면 비움)',
    ADD COLUMN user2_spoke_at DATETIME(6) DEFAULT NULL COMMENT 'user2 가 마지막으로 보낸 일시 (다시 친구가 되면 비움)',
    ADD COLUMN silent_since DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '말이 없는 기간을 세기 시작한 일시',
    ADD COLUMN week_warned_at DATETIME(6) DEFAULT NULL COMMENT '7일째 알림을 보낸 일시',
    ADD COLUMN last_warned_at DATETIME(6) DEFAULT NULL COMMENT '끝나기 하루 전 알림을 보낸 일시';
