-- 맞선 설문을 소개 점수에 반영 (2026-12-25)
ALTER TABLE tb_survey_question ADD COLUMN importance INT NOT NULL DEFAULT 2 COMMENT '중요도 (1~3). 클수록 소개 점수에 크게 반영';
ALTER TABLE tb_survey_question ADD COLUMN compare_code VARCHAR(10) NOT NULL DEFAULT 'SAME' COMMENT '비교 방법 (SAME: 같아야 맞음, CLOSE: 가까울수록 맞음)';

ALTER TABLE tb_user_recommendation ADD COLUMN survey_score INT NOT NULL DEFAULT 0 COMMENT '설문 점수 (0~100). 함께 답한 문항이 적으면 총점에 넣지 않음';
ALTER TABLE tb_user_recommendation ADD COLUMN survey_count INT NOT NULL DEFAULT 0 COMMENT '두 회원이 함께 답한 설문 문항 수';
