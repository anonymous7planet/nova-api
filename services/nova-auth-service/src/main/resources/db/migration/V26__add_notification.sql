-- 회원 알림함 표 추가 (2026-12-25)
CREATE TABLE tb_user_notification (
    notification_id BIGINT      NOT NULL AUTO_INCREMENT,
    user_id         BIGINT      NOT NULL COMMENT '알림을 받는 회원 ID',
    type_code       VARCHAR(30) NOT NULL COMMENT '알림 종류',
    actor_user_id   BIGINT COMMENT '알림을 생기게 한 회원 ID (없으면 NULL)',
    reference_id    BIGINT COMMENT '관련 번호 (종류에 따라 친구 요청, 채팅방, 제재 번호)',
    notified_at     DATETIME(6) NOT NULL COMMENT '알림이 생긴 일시',
    read_at         DATETIME(6) COMMENT '읽은 일시',
    created_by      BIGINT,
    created_at      DATETIME(6),
    modified_by     BIGINT,
    modified_at     DATETIME(6),
    PRIMARY KEY (notification_id),
    INDEX idx_user_notification_user (user_id, notification_id),
    INDEX idx_user_notification_actor (actor_user_id),
    INDEX idx_user_notification_notified_at (notified_at)
) COMMENT '회원 알림';
