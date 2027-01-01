-- 회원의 접속(로그인) 기록 (F-31). 보관 기간은 미정(법 확인 필요)이며, 탈퇴 개인정보를 지울 때 함께 지운다
CREATE TABLE tb_user_login_history (
    history_id   BIGINT       NOT NULL AUTO_INCREMENT,
    user_id      BIGINT       NOT NULL COMMENT '회원 번호',
    logged_at    DATETIME(6)  NOT NULL,
    device_id    VARCHAR(128) NOT NULL,
    device_type  VARCHAR(30)  NULL,
    app_version  VARCHAR(30)  NULL,
    ip_address   VARCHAR(45)  NULL COMMENT '접속 IP (관리자 이상만 조회)',
    PRIMARY KEY (history_id),
    KEY idx_user_login_history_user (user_id, logged_at)
) COMMENT '회원 접속 기록';
