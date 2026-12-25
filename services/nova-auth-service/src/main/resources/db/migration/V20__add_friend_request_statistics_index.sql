-- 매칭 통계에서 기간으로 셀 때 친구 요청 전체를 읽지 않게 한다 (2026-12-25)
CREATE INDEX idx_friend_request_requested_at ON tb_friend_request (requested_at);
CREATE INDEX idx_friend_request_accepted_at ON tb_friend_request (accepted_at);
