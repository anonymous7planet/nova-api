-- Kafka 중복 처리 방지 표 추가 (2026-12-24)
-- 다른 서비스가 보낸 관리자 활동을 한 번만 저장한다. 모양은 nova-messaging 의 processed-event.sql 과 같다.
CREATE TABLE IF NOT EXISTS tb_processed_event (
    consumer_group VARCHAR(255) NOT NULL COMMENT '구독 그룹',
    event_id       VARCHAR(64)  NOT NULL COMMENT '이벤트 고유 번호 (NovaEvent.eventId)',
    topic          VARCHAR(255) NOT NULL COMMENT '토픽 이름',
    processed_at   DATETIME(6)  NOT NULL COMMENT '처리 시각',
    PRIMARY KEY (consumer_group, event_id),
    INDEX idx_processed_event_processed_at (processed_at)
);
