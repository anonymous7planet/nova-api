-- 수동 매칭 표 추가 (2026-12-26)
CREATE TABLE tb_manual_matching (
    manual_matching_id BIGINT NOT NULL AUTO_INCREMENT,
    user1_id           BIGINT NOT NULL COMMENT '관리자가 먼저 고른 회원 ID',
    user2_id           BIGINT NOT NULL COMMENT '후보에서 고른 회원 ID',
    total_score        INT    NOT NULL COMMENT '이어 줄 때의 소개 점수 (0~100)',
    reason             TEXT COMMENT '고른 이유 (암호화). 둘 중 한 명의 개인정보를 지우면 함께 지움',
    matched_by         BIGINT NOT NULL COMMENT '이어 준 관리자 ID',
    matched_at         DATETIME(6) NOT NULL COMMENT '이어 준 일시',
    created_by         BIGINT,
    created_at         DATETIME(6),
    modified_by        BIGINT,
    modified_at        DATETIME(6),
    PRIMARY KEY (manual_matching_id),
    INDEX idx_manual_matching_user1 (user1_id),
    INDEX idx_manual_matching_user2 (user2_id)
) COMMENT '관리자가 두 회원을 서로에게 소개한 기록';

ALTER TABLE tb_user_recommendation ADD COLUMN manual_matching_id BIGINT COMMENT '수동 매칭 번호. 자동 소개면 비어 있음';
CREATE INDEX idx_user_recommendation_manual ON tb_user_recommendation (manual_matching_id);
