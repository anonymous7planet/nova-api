-- 위반 점수 유효기간을 1년에서 2년으로 변경 (2026-12-25). 기간은 코드(SanctionPolicy)에 있고, 여기서는 칸 설명만 맞춘다
ALTER TABLE tb_user_sanction MODIFY COLUMN total_points INT NOT NULL COMMENT '이 제재까지 더한 최근 2년 점수';
