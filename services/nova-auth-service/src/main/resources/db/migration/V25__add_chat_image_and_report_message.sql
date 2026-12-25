-- 채팅 사진과 신고 증거 대화 (2026-12-25)
ALTER TABLE tb_chat_message MODIFY COLUMN content VARCHAR(5000) COMMENT '대화 내용 (암호화). 사진이면 NULL';
ALTER TABLE tb_chat_message ADD COLUMN image_key VARCHAR(100) COMMENT '사진 저장 위치 (서버가 만든 이름). 글이면 NULL';

CREATE TABLE tb_user_report_message (
    report_message_id BIGINT      NOT NULL AUTO_INCREMENT,
    report_id         BIGINT      NOT NULL COMMENT '신고 번호',
    chat_message_id   BIGINT      NOT NULL COMMENT '원래 대화 번호',
    sender_user_id    BIGINT      NOT NULL COMMENT '보낸 회원 ID',
    content           VARCHAR(5000) COMMENT '대화 내용 (암호화). 사진이면 NULL',
    image_key         VARCHAR(100) COMMENT '사진 저장 위치. 글이면 NULL',
    sent_at           DATETIME(6) NOT NULL COMMENT '보낸 일시',
    created_by        BIGINT,
    created_at        DATETIME(6),
    modified_by       BIGINT,
    modified_at       DATETIME(6),
    PRIMARY KEY (report_message_id),
    UNIQUE KEY uk_user_report_message (report_id, chat_message_id)
) COMMENT '신고할 때 함께 저장한 최근 대화';
