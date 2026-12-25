-- 친구 요청 표 추가 (2026-12-25). 수락하면 이 행이 친구 관계가 된다
CREATE TABLE tb_friend_request (
    friend_request_id BIGINT      NOT NULL AUTO_INCREMENT,
    requester_user_id BIGINT      NOT NULL COMMENT '요청을 보낸 회원 ID',
    receiver_user_id  BIGINT      NOT NULL COMMENT '요청을 받은 회원 ID',
    status_code       VARCHAR(20) NOT NULL COMMENT '상태 (PENDING, ACCEPTED, REJECTED, CANCELLED, ENDED)',
    requested_at      DATETIME(6) NOT NULL COMMENT '요청 일시',
    accepted_at       DATETIME(6) COMMENT '수락 일시 (친구가 된 일시)',
    rejected_at       DATETIME(6) COMMENT '거절 일시',
    cancelled_at      DATETIME(6) COMMENT '보낸 쪽이 취소한 일시',
    ended_at          DATETIME(6) COMMENT '친구를 끊었거나 차단·신고로 끝난 일시',
    created_by        BIGINT,
    created_at        DATETIME(6),
    modified_by       BIGINT,
    modified_at       DATETIME(6),
    PRIMARY KEY (friend_request_id),
    UNIQUE KEY uk_friend_request_users (requester_user_id, receiver_user_id),
    INDEX idx_friend_request_receiver (receiver_user_id, status_code)
) COMMENT '친구 요청';
