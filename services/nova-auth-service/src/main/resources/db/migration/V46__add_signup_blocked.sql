-- 가입이 영구 반려된 계정은 탈퇴한 뒤에도 같은 정보로 다시 가입할 수 없다 (#199)
ALTER TABLE tb_user
    ADD COLUMN signup_blocked_yn CHAR(1) NOT NULL DEFAULT 'N' COMMENT '가입 영구 반려 (재가입 차단)';
