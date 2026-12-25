-- 고객센터 문의 표 추가 (2026-12-25)
CREATE TABLE tb_inquiry (
    inquiry_id    BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL COMMENT '문의한 회원 ID',
    category_code VARCHAR(20)  NOT NULL COMMENT '문의 종류',
    title         VARCHAR(512) NOT NULL COMMENT '제목 (암호화)',
    content       TEXT         NOT NULL COMMENT '내용 (암호화)',
    inquired_at   DATETIME(6)  NOT NULL COMMENT '문의한 일시',
    answer        TEXT COMMENT '답변 (암호화). 답변 전이면 NULL',
    answered_by   BIGINT COMMENT '답변한 관리자 ID',
    answered_at   DATETIME(6) COMMENT '답변한 일시. 답변 전이면 NULL',
    created_by    BIGINT,
    created_at    DATETIME(6),
    modified_by   BIGINT,
    modified_at   DATETIME(6),
    PRIMARY KEY (inquiry_id),
    INDEX idx_inquiry_user (user_id, inquired_at),
    INDEX idx_inquiry_answered_at (answered_at)
) COMMENT '고객센터 문의';

CREATE TABLE tb_inquiry_file (
    file_id       BIGINT       NOT NULL AUTO_INCREMENT,
    inquiry_id    BIGINT       NOT NULL COMMENT '문의 번호',
    storage_key   VARCHAR(100) NOT NULL COMMENT '저장 위치 (서버가 만든 이름)',
    original_name VARCHAR(200) NOT NULL COMMENT '회원이 올린 파일 이름',
    content_type  VARCHAR(50)  NOT NULL COMMENT '파일 형식. 화면에 보여 줄 수 있는 이미지만 image/* 이다',
    file_size     BIGINT       NOT NULL COMMENT '파일 크기 (바이트)',
    created_by    BIGINT,
    created_at    DATETIME(6),
    modified_by   BIGINT,
    modified_at   DATETIME(6),
    PRIMARY KEY (file_id),
    INDEX idx_inquiry_file_inquiry (inquiry_id)
) COMMENT '문의 첨부 파일';
