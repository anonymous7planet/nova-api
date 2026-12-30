-- 회사명·학교 공개 여부·유치원·대학원(#249, #211), 특기
ALTER TABLE tb_user_profile
    ADD COLUMN company_name      VARCHAR(100) DEFAULT NULL COMMENT '회사명',
    ADD COLUMN company_public_yn CHAR(1)      NOT NULL DEFAULT 'N' COMMENT '회사명을 다른 회원에게 보여 줄지',
    ADD COLUMN kindergarten      VARCHAR(100) DEFAULT NULL COMMENT '출신 유치원',
    ADD COLUMN graduate_school   VARCHAR(100) DEFAULT NULL COMMENT '출신 대학원',
    ADD COLUMN graduate_major    VARCHAR(100) DEFAULT NULL COMMENT '대학원 전공',
    ADD COLUMN school_public_yn  CHAR(1)      NOT NULL DEFAULT 'N' COMMENT '유치원~고등학교 이름을 다른 회원에게 보여 줄지';

CREATE TABLE tb_user_specialty (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    created_by     BIGINT      DEFAULT NULL,
    modified_by    BIGINT      DEFAULT NULL,
    created_at     DATETIME(6) DEFAULT NULL,
    modified_at    DATETIME(6) DEFAULT NULL,
    user_id        BIGINT      NOT NULL COMMENT '회원 ID',
    specialty_code VARCHAR(20) NOT NULL COMMENT '특기 코드 (SpecialtyCode)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_specialty_user_code (user_id, specialty_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '회원 특기';
