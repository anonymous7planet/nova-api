-- 소개 점수 비율 표 추가 (2026-12-26)
-- 바꿀 때마다 줄을 추가하고 번호가 가장 큰 줄을 쓴다. 지난 비율을 남겨야 바꾸기 전과 후의 결과를 비교할 수 있다.
CREATE TABLE tb_matching_weight (
    weight_id   BIGINT NOT NULL AUTO_INCREMENT,
    hobby       INT    NOT NULL COMMENT '관심사 비율. 네 비율을 더하면 100',
    age         INT    NOT NULL COMMENT '나이 비율',
    region      INT    NOT NULL COMMENT '사는 곳 비율',
    lifestyle   INT    NOT NULL COMMENT '생활 습관 비율',
    created_by  BIGINT,
    created_at  DATETIME(6),
    modified_by BIGINT,
    modified_at DATETIME(6),
    PRIMARY KEY (weight_id)
) COMMENT '소개 점수 비율';

-- 지금까지 코드에 고정돼 있던 비율
INSERT INTO tb_matching_weight (hobby, age, region, lifestyle, created_at, modified_at) VALUES (40, 25, 20, 15, NOW(6), NOW(6));

-- 지금까지의 소개는 모두 위의 비율(1번)로 계산했다
ALTER TABLE tb_user_recommendation ADD COLUMN weight_id BIGINT NOT NULL DEFAULT 1 COMMENT '점수를 계산한 비율 번호';

ALTER TABLE tb_user_recommendation MODIFY COLUMN hobby_score INT NOT NULL COMMENT '관심사 점수 (0~관심사 비율)';
ALTER TABLE tb_user_recommendation MODIFY COLUMN age_score INT NOT NULL COMMENT '나이 점수 (0~나이 비율)';
ALTER TABLE tb_user_recommendation MODIFY COLUMN region_score INT NOT NULL COMMENT '사는 곳 점수 (0~사는 곳 비율)';
ALTER TABLE tb_user_recommendation MODIFY COLUMN lifestyle_score INT NOT NULL COMMENT '생활 습관 점수 (0~생활 습관 비율)';
