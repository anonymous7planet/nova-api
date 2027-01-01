-- 이미지 팝업·배너 (#273). 칸에는 파일 이름만 저장한다
ALTER TABLE tb_display
    ADD COLUMN content_type_code VARCHAR(10) NOT NULL DEFAULT 'TEXT' COMMENT '종류 (TEXT, IMAGE)',
    ADD COLUMN image_ko          VARCHAR(50) DEFAULT NULL COMMENT '한국어 이미지 파일',
    ADD COLUMN image_en          VARCHAR(50) DEFAULT NULL COMMENT '영어 이미지 파일',
    ADD COLUMN image_ja          VARCHAR(50) DEFAULT NULL COMMENT '일본어 이미지 파일',
    ADD COLUMN image_zh          VARCHAR(50) DEFAULT NULL COMMENT '중국어 이미지 파일';
