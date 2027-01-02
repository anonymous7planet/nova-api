-- 재가입할 때 옛 계정의 CI 를 비우므로, 같은 본인인증의 과거 기록을 찾을 수 있게 해시를 남긴다 (ADM-A5)
ALTER TABLE tb_user
    ADD COLUMN released_ci_hash VARCHAR(100) NULL COMMENT '재가입으로 비운 CI 해시 (같은 본인인증의 과거 기록 조회용)',
    ADD KEY idx_user_released_ci_hash (released_ci_hash);
