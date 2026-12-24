-- 공지사항 표 추가 (2026-12-24)
CREATE TABLE tb_notice (
    notice_id   BIGINT       NOT NULL AUTO_INCREMENT,
    site_code   VARCHAR(20)  NOT NULL COMMENT '노출할 사이트 (NOVA_APP 등)',
    title       VARCHAR(100) NOT NULL COMMENT '제목 (한국어)',
    title_en    VARCHAR(100) NOT NULL COMMENT '제목 (영어)',
    title_ja    VARCHAR(100) COMMENT '제목 (일본어)',
    title_zh    VARCHAR(100) COMMENT '제목 (중국어)',
    content     TEXT         NOT NULL COMMENT '본문 (한국어)',
    content_en  TEXT         NOT NULL COMMENT '본문 (영어)',
    content_ja  TEXT COMMENT '본문 (일본어)',
    content_zh  TEXT COMMENT '본문 (중국어)',
    pinned_yn   VARCHAR(1)   NOT NULL COMMENT '맨 위 고정 여부 (Y/N)',
    publish_at  DATETIME(6)  NOT NULL COMMENT '게시 일시 (한국 시간)',
    visible_yn  VARCHAR(1)   NOT NULL COMMENT '공개 여부 (Y/N)',
    created_by  BIGINT,
    created_at  DATETIME(6),
    modified_by BIGINT,
    modified_at DATETIME(6),
    PRIMARY KEY (notice_id),
    INDEX idx_notice_site_visible_publish (site_code, visible_yn, publish_at)
) COMMENT '공지사항';
