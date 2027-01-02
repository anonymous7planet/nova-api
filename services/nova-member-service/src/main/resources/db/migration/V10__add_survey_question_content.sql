-- 설문 문항의 내용(설명 글) (#303). 기존 문항은 비어 있다
ALTER TABLE tb_survey_question
    ADD COLUMN content    VARCHAR(200) DEFAULT NULL COMMENT '내용 (한국어)',
    ADD COLUMN content_en VARCHAR(200) DEFAULT NULL COMMENT '내용 (영어)',
    ADD COLUMN content_ja VARCHAR(200) DEFAULT NULL COMMENT '내용 (일본어)',
    ADD COLUMN content_zh VARCHAR(200) DEFAULT NULL COMMENT '내용 (중국어)';
