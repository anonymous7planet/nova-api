-- 회원 목록의 사는 곳 조건과 신고 횟수 정렬 (2026-12-25)
-- city 는 암호화할 때마다 값이 달라 찾을 수 없으므로 검색용 해시를 따로 둔다. 기존 회원의 값은 서버가 시작될 때 채운다 (CityHashInitializer)
ALTER TABLE tb_user_privacy
    ADD COLUMN city_hash VARCHAR(100) COMMENT '거주 시/도 해시 (검색용)',
    ADD INDEX idx_user_privacy_city_hash (city_hash);

ALTER TABLE tb_user
    ADD INDEX idx_user_report_count (report_count);
