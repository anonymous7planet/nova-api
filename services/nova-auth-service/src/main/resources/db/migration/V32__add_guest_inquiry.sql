-- 비회원 1:1 문의 표 추가 (2026-12-25)
CREATE TABLE tb_guest_inquiry (
    inquiry_id        BIGINT       NOT NULL AUTO_INCREMENT,
    inquiry_no        VARCHAR(20)  NOT NULL COMMENT '접수 번호. 답변을 확인할 때 쓴다',
    category_code     VARCHAR(20)  NOT NULL COMMENT '분류 (SERVICE, SIGNUP, PARTNERSHIP, OTHER)',
    name              VARCHAR(512) NOT NULL COMMENT '이름 (암호화)',
    email             VARCHAR(512) NOT NULL COMMENT '이메일 (암호화)',
    title             VARCHAR(512) NOT NULL COMMENT '제목 (암호화)',
    content           TEXT         NOT NULL COMMENT '내용 (암호화)',
    password          VARCHAR(100) NOT NULL COMMENT '조회 비밀번호 (해시)',
    privacy_agreed_at DATETIME(6)  NOT NULL COMMENT '개인정보 수집에 동의한 일시',
    inquired_at       DATETIME(6)  NOT NULL COMMENT '문의한 일시',
    answer            TEXT COMMENT '답변 (암호화). 답변 전이면 NULL',
    answered_by       BIGINT COMMENT '답변한 관리자 ID',
    answered_at       DATETIME(6) COMMENT '답변한 일시. 답변 전이면 NULL',
    created_by        BIGINT,
    created_at        DATETIME(6),
    modified_by       BIGINT,
    modified_at       DATETIME(6),
    PRIMARY KEY (inquiry_id),
    UNIQUE KEY uk_guest_inquiry_no (inquiry_no),
    INDEX idx_guest_inquiry_answered_at (answered_at)
) COMMENT '비회원 1:1 문의';
