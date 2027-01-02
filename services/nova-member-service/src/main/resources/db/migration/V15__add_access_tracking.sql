-- 마지막 접속과 미접속 정리 (#201). 지금 있는 회원은 배포한 시각부터 센다
ALTER TABLE tb_user_profile
    ADD COLUMN last_access_at      DATETIME(6) DEFAULT CURRENT_TIMESTAMP(6) COMMENT '마지막 접속 일시 (미접속 기간을 세는 기준)',
    ADD COLUMN inactive_notice_day INT         NOT NULL DEFAULT 0 COMMENT '마지막으로 보낸 미접속 안내 (0, 5, 7, 23, 30)',
    ADD COLUMN inactive_warned_at  DATETIME(6) DEFAULT NULL COMMENT '23일 안내를 보낸 일시',
    ADD COLUMN dormant_at          DATETIME(6) DEFAULT NULL COMMENT '휴면이 된 일시';

-- 하루 단위 접속 기록 (연속 접속에도 쓴다)
CREATE TABLE tb_user_access_day
(
    user_id     BIGINT NOT NULL COMMENT '회원 ID',
    access_date DATE   NOT NULL COMMENT '접속한 날 (한국 시간)',
    PRIMARY KEY (user_id, access_date)
) COMMENT '하루 단위 접속 기록';
