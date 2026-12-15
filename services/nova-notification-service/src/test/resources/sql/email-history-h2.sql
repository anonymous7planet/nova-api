-- EmailHistoryTransactionTest 전용 (메모리 DB H2). 엔티티의 columnDefinition 은 MySQL 문법이라 H2에서 자동 생성할 수 없다.
CREATE TABLE IF NOT EXISTS tb_email_history (
    email_history_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    external_id      VARCHAR(36)  NOT NULL UNIQUE,
    recipient_id     BIGINT,
    recipient_email  VARCHAR(512) NOT NULL,
    template_path    VARCHAR(100) NOT NULL,
    subject          VARCHAR(500) NOT NULL,
    variables        LONGTEXT,
    status           VARCHAR(20)  NOT NULL,
    retry_count      INT          NOT NULL DEFAULT 0,
    error_message    TEXT,
    sent_at          DATETIME,
    created_at       DATETIME,
    modified_at      DATETIME,
    created_by       BIGINT,
    modified_by      BIGINT
);
