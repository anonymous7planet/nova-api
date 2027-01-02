-- 알림 종류별 끄고 켜기 (#197). 한 줄이 없으면 모두 켜진 것이다
CREATE TABLE tb_user_notification_setting (
    user_id         BIGINT      NOT NULL COMMENT '회원 ID',
    meeting_yn      CHAR(1)     NOT NULL COMMENT '모임 알림',
    friend_chat_yn  CHAR(1)     NOT NULL COMMENT '친구·채팅 알림',
    introduction_yn CHAR(1)     NOT NULL COMMENT '소개 알림',
    notice_yn       CHAR(1)     NOT NULL COMMENT '안내 알림',
    created_by      BIGINT      DEFAULT NULL,
    created_at      DATETIME(6) DEFAULT NULL,
    modified_by     BIGINT      DEFAULT NULL,
    modified_at     DATETIME(6) DEFAULT NULL,
    PRIMARY KEY (user_id)
) COMMENT '회원 알림 설정';
