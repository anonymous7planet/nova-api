-- 회원 상태가 바뀐 기록 (F-31). 추가만 하고 고치거나 지우지 않는다
CREATE TABLE tb_user_status_history (
    history_id    BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL COMMENT '회원 번호',
    from_status   VARCHAR(10)  NULL COMMENT '이전 상태 (처음 가입이면 없음)',
    to_status     VARCHAR(10)  NOT NULL COMMENT '바뀐 상태',
    reason        VARCHAR(500) NULL COMMENT '관리자가 적은 사유',
    actor_user_id BIGINT       NULL COMMENT '처리한 관리자 (본인·자동이면 없음)',
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (history_id),
    KEY idx_user_status_history_user (user_id, history_id)
) COMMENT '회원 상태 이력';
