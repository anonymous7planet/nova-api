-- 보낼 편지함(Outbox) 표 추가 (2026-12-23)
-- 업무 데이터와 함께 저장한 이벤트를 Kafka로 보낼 때까지 보관한다. 보내면 지운다. 모양은 nova-messaging 의 outbox-event.sql 과 같다.
CREATE TABLE tb_outbox_event (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    event_id        VARCHAR(64)  NOT NULL COMMENT '이벤트 고유 번호 (NovaEvent.eventId)',
    topic           VARCHAR(255) NOT NULL COMMENT '토픽 이름',
    payload         MEDIUMTEXT   NOT NULL COMMENT '이벤트 JSON (서비스에 따라 암호화)',
    trace_parent    VARCHAR(64)  NULL     COMMENT '이벤트를 만든 요청의 추적 번호',
    attempts        INT          NOT NULL COMMENT '전송 실패 횟수',
    next_attempt_at DATETIME(6)  NOT NULL COMMENT '다음 전송 시각',
    created_at      DATETIME(6)  NOT NULL COMMENT '저장 시각',
    PRIMARY KEY (id),
    INDEX idx_outbox_event_next_attempt_at (next_attempt_at, id)
);
