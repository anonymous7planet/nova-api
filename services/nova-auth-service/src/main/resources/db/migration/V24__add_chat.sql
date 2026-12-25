-- 채팅방과 대화 표 추가 (2026-12-25). 친구가 되면 채팅방이 생긴다
CREATE TABLE tb_chat_room (
    chat_room_id          BIGINT      NOT NULL AUTO_INCREMENT,
    user1_id              BIGINT      NOT NULL COMMENT '회원 ID (둘 중 작은 번호)',
    user2_id              BIGINT      NOT NULL COMMENT '회원 ID (둘 중 큰 번호)',
    user1_read_message_id BIGINT      NOT NULL COMMENT 'user1 이 읽은 마지막 대화 번호 (없으면 0)',
    user2_read_message_id BIGINT      NOT NULL COMMENT 'user2 가 읽은 마지막 대화 번호 (없으면 0)',
    last_message_id       BIGINT      NOT NULL COMMENT '마지막 대화 번호 (없으면 0)',
    last_active_at        DATETIME(6) NOT NULL COMMENT '마지막 대화 일시 (없으면 친구가 된 일시)',
    closed_at             DATETIME(6) COMMENT '차단·신고로 닫힌 일시. 닫히면 양쪽 모두 볼 수 없다',
    created_by            BIGINT,
    created_at            DATETIME(6),
    modified_by           BIGINT,
    modified_at           DATETIME(6),
    PRIMARY KEY (chat_room_id),
    UNIQUE KEY uk_chat_room_users (user1_id, user2_id),
    INDEX idx_chat_room_user2 (user2_id)
) COMMENT '채팅방';

CREATE TABLE tb_chat_message (
    chat_message_id BIGINT        NOT NULL AUTO_INCREMENT,
    chat_room_id    BIGINT        NOT NULL COMMENT '채팅방 번호',
    sender_user_id  BIGINT        NOT NULL COMMENT '보낸 회원 ID',
    content         VARCHAR(5000) NOT NULL COMMENT '대화 내용 (암호화)',
    sent_at         DATETIME(6)   NOT NULL COMMENT '보낸 일시',
    created_by      BIGINT,
    created_at      DATETIME(6),
    modified_by     BIGINT,
    modified_at     DATETIME(6),
    PRIMARY KEY (chat_message_id),
    INDEX idx_chat_message_room (chat_room_id, chat_message_id)
) COMMENT '채팅 대화';

-- 이미 친구인 회원의 채팅방
INSERT INTO tb_chat_room (user1_id, user2_id, user1_read_message_id, user2_read_message_id, last_message_id, last_active_at, created_at, modified_at)
SELECT LEAST(requester_user_id, receiver_user_id), GREATEST(requester_user_id, receiver_user_id), 0, 0, 0, MAX(accepted_at), NOW(6), NOW(6)
FROM tb_friend_request
WHERE status_code = 'ACCEPTED'
GROUP BY LEAST(requester_user_id, receiver_user_id), GREATEST(requester_user_id, receiver_user_id);
