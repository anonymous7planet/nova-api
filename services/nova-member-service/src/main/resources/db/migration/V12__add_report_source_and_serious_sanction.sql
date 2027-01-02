-- 신고가 생긴 곳. 예전 신고는 친구찾기로 둔다
ALTER TABLE tb_user_report
    ADD COLUMN source_code VARCHAR(10) NOT NULL DEFAULT 'FRIEND' COMMENT '신고 출처 (FRIEND, DATE, MATCH)';
-- 심각한 위반: 점수와 관계없이 바로 정지하고 최고관리자가 영구 정지를 결정한다
ALTER TABLE tb_user_sanction
    ADD COLUMN serious_yn VARCHAR(1) NOT NULL DEFAULT 'N' COMMENT '심각한 위반 여부';
