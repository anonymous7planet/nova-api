-- nova-system-service 첫 테이블 (Flyway)
-- 이미 실행된 파일은 고치지 않는다. 바꿀 것이 있으면 V2__설명.sql 처럼 새 파일을 추가한다.
-- 외래 키 이름은 JPA 가 만들던 이름이다. 전에 JPA 로 만든 DB 와 새 DB 의 모양이 같도록 그대로 둔다.

CREATE TABLE tb_common_code (
    code_id        VARCHAR(20)  NOT NULL COMMENT '코드 식별자 (예: H_SOCCER, REL_CHRISTIAN)',
    group_code     VARCHAR(20)  NOT NULL COMMENT '그룹 코드 (예: HOBBY, RELIGION, EDUCATION)',
    code_name      VARCHAR(100) NOT NULL COMMENT '코드 명칭 (예: 축구, 기독교) - 한국어 명칭',
    code_name_en   VARCHAR(100) NOT NULL COMMENT '영어 명칭',
    code_name_ja   VARCHAR(100) COMMENT '일본어 명칭',
    code_name_zh   VARCHAR(100) COMMENT '중국어 명칭',
    sort_order     INT COMMENT '정렬 순서',
    is_used        CHAR(1) DEFAULT 'Y' COMMENT '사용 여부 (Y/N)',
    is_display     CHAR(1) DEFAULT 'Y' COMMENT '프론트 노출 여부 (Y/N)',
    parent_code_id VARCHAR(20) COMMENT '부모 코드 ID (계층형 구조)',
    created_by     BIGINT,
    created_at     DATETIME(6),
    modified_by    BIGINT,
    modified_at    DATETIME(6),
    PRIMARY KEY (code_id),
    CONSTRAINT FKg02362hp07bdq1muw9w2b9r75 FOREIGN KEY (parent_code_id) REFERENCES tb_common_code (code_id)
) COMMENT '공통 코드';
