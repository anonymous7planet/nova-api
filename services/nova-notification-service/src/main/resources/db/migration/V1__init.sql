-- nova-notification-service 첫 테이블 (Flyway)
-- 이미 실행된 파일은 고치지 않는다. 바꿀 것이 있으면 V2__설명.sql 처럼 새 파일을 추가한다.
-- 키 이름은 JPA 가 만들던 이름이다. 전에 JPA 로 만든 DB 와 새 DB 의 모양이 같도록 그대로 둔다.

-- 메일 발송 이력
CREATE TABLE tb_email_history (
    email_history_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '이메일 발송 이력 고유 번호',
    external_id      VARCHAR(36)  NOT NULL COMMENT '외부 참조용 UUID',
    recipient_id     BIGINT COMMENT '수신자 내부 식별 ID (비회원 가능)',
    recipient_email  VARCHAR(512) NOT NULL COMMENT '암호화된 수신 이메일 주소',
    template_path    VARCHAR(100) NOT NULL COMMENT '템플릿 파일 위치',
    subject          VARCHAR(500) NOT NULL COMMENT '발송 당시 메일 제목',
    variables        LONGTEXT COMMENT '발송 데이터 세트(JSON)',
    status           VARCHAR(20)  NOT NULL COMMENT '발송 상태',
    retry_count      INT          NOT NULL DEFAULT 0 COMMENT '현재 재시도 횟수',
    error_message    TEXT COMMENT '실패 사유 메시지',
    sent_at          DATETIME COMMENT '최종 발송 성공 시각',
    created_by       BIGINT,
    created_at       DATETIME(6),
    modified_by      BIGINT,
    modified_at      DATETIME(6),
    PRIMARY KEY (email_history_id),
    UNIQUE KEY UKp12iamqbkj8bdwbal0xckg0d0 (external_id),
    KEY idx_external_id (external_id),
    KEY idx_recipient_id (recipient_id),
    KEY idx_status (status),
    KEY idx_created_at (created_at)
) COMMENT '메일 발송 이력';

-- Kafka 중복 처리 방지 기록 (nova-messaging). nova-messaging 의 nova/messaging/processed-event.sql 과 같은 모양
CREATE TABLE IF NOT EXISTS tb_processed_event (
    consumer_group VARCHAR(255) NOT NULL COMMENT '구독 그룹',
    event_id       VARCHAR(64)  NOT NULL COMMENT '이벤트 고유 번호 (NovaEvent.eventId)',
    topic          VARCHAR(255) NOT NULL COMMENT '토픽 이름',
    processed_at   DATETIME(6)  NOT NULL COMMENT '처리 시각',
    PRIMARY KEY (consumer_group, event_id),
    INDEX idx_processed_event_processed_at (processed_at)
);
