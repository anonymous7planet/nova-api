-- 신고 첨부 파일 표 추가 (2026-12-24)
CREATE TABLE tb_user_report_file (
    file_id       BIGINT       NOT NULL AUTO_INCREMENT,
    report_id     BIGINT       NOT NULL COMMENT '신고 번호',
    storage_key   VARCHAR(100) NOT NULL COMMENT '저장 위치 (서버가 만든 이름)',
    original_name VARCHAR(200) NOT NULL COMMENT '회원이 올린 파일 이름',
    content_type  VARCHAR(50)  NOT NULL COMMENT '파일 형식. 화면에 보여 줄 수 있는 이미지만 image/* 이다',
    file_size     BIGINT       NOT NULL COMMENT '파일 크기 (바이트)',
    created_by    BIGINT,
    created_at    DATETIME(6),
    modified_by   BIGINT,
    modified_at   DATETIME(6),
    PRIMARY KEY (file_id),
    INDEX idx_user_report_file_report (report_id)
) COMMENT '신고 첨부 파일';
