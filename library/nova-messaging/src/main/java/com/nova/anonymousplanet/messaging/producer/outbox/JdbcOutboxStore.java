package com.nova.anonymousplanet.messaging.producer.outbox;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.transaction.support.TransactionOperations;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer.outbox
 * fileName : JdbcOutboxStore
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * 서비스 DB의 tb_outbox_event 표에 넣고, 보낼 것을 꺼내고, 보낸 것을 지운다.
 * 꺼낼 때는 행을 잠깐 잠그고 "다음 시도 시각"을 뒤로 미룬 뒤 바로 놓아준다.
 * - 다른 서버는 미뤄진 이벤트를 꺼내지 않으므로 같은 이벤트를 동시에 보내지 않는다
 * - Kafka를 기다리는 동안 DB 연결을 붙잡지 않는다
 * - 보내는 도중 서버가 꺼지면 미룬 시각이 지난 뒤 다른 서버가 다시 보낸다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class JdbcOutboxStore {

    private final JdbcOperations jdbc;
    private final TransactionOperations claimTransaction;

    /** 호출한 쪽의 트랜잭션에 참여한다. 업무 데이터가 취소되면 이 행도 취소된다. */
    public void save(String eventId, String topic, String payload, String traceParent) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.update("INSERT INTO tb_outbox_event (event_id, topic, payload, trace_parent, attempts, next_attempt_at, created_at) "
                + "VALUES (?, ?, ?, ?, 0, ?, ?)", eventId, topic, payload, traceParent, now, now);
    }

    /**
     * 보낼 때가 된 이벤트를 하나 꺼낸다.
     *
     * @param lease 이 시간 동안 다른 서버가 같은 이벤트를 꺼내지 못한다. 한 건을 보내는 시간보다 길어야 한다
     */
    public Optional<OutboxMessage> claimNext(Duration lease) {
        return claimTransaction.execute(status -> {
            LocalDateTime now = LocalDateTime.now();
            // SKIP LOCKED: 다른 서버가 잠근 행은 기다리지 않고 건너뛴다
            List<OutboxMessage> found = jdbc.query(
                    "SELECT id, event_id, topic, payload, trace_parent, attempts FROM tb_outbox_event "
                            + "WHERE next_attempt_at <= ? ORDER BY next_attempt_at, id LIMIT 1 FOR UPDATE SKIP LOCKED",
                    (rs, rowNum) -> new OutboxMessage(rs.getLong("id"), rs.getString("event_id"), rs.getString("topic"),
                            rs.getString("payload"), rs.getString("trace_parent"), rs.getInt("attempts")),
                    now);
            if (found.isEmpty()) {
                return Optional.empty();
            }
            jdbc.update("UPDATE tb_outbox_event SET next_attempt_at = ? WHERE id = ?", now.plus(lease), found.getFirst().id());
            return Optional.of(found.getFirst());
        });
    }

    public void delete(long id) {
        jdbc.update("DELETE FROM tb_outbox_event WHERE id = ?", id);
    }

    public void retryAfter(long id, Duration delay) {
        jdbc.update("UPDATE tb_outbox_event SET attempts = attempts + 1, next_attempt_at = ? WHERE id = ?",
                LocalDateTime.now().plus(delay), id);
    }

    /** 표를 읽을 수 없으면 예외 */
    public void verifyTable() {
        jdbc.queryForList("SELECT id FROM tb_outbox_event WHERE 1 = 0");
    }
}
