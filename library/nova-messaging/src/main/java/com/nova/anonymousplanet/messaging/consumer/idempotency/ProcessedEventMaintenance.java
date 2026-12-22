package com.nova.anonymousplanet.messaging.consumer.idempotency;

import com.nova.anonymousplanet.messaging.configuration.NovaKafkaIdempotencyProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.consumer.idempotency
 * fileName : ProcessedEventMaintenance
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 처리 기록 표(tb_processed_event) 준비와 정리
 * - Kafka 리스너가 시작되기 전에 표를 만들거나(initialize-schema=true) 표가 있는지 확인한다.
 *   표가 없는 채로 시작하면 모든 이벤트가 실패해 DLT로 가므로, 서비스 시작을 멈추고 이유를 알린다
 * - 보관 기간(retention)이 지난 기록을 하루에 한 번 지운다
 * - {@code @KafkaListener}가 없는 서비스에서는 아무것도 하지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class ProcessedEventMaintenance implements SmartLifecycle {

    private final KafkaListenerEndpointRegistry listenerRegistry;
    private final DataSource dataSource;
    private final JdbcOperations jdbc;
    private final ProcessedEventStore store;
    private final NovaKafkaIdempotencyProperties properties;

    private volatile ScheduledExecutorService cleaner;

    @Override
    public void start() {
        if (listenerRegistry.getListenerContainerIds().isEmpty()) {
            return;
        }
        if (properties.initializeSchema()) {
            ResourceDatabasePopulator populator =
                    new ResourceDatabasePopulator(new ClassPathResource("nova/messaging/processed-event.sql"));
            populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
            DatabasePopulatorUtils.execute(populator, dataSource);
        }
        verifyTable();

        cleaner = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().daemon().name("nova-processed-event-cleaner").factory());
        cleaner.scheduleWithFixedDelay(this::clean, 1, TimeUnit.DAYS.toMinutes(1), TimeUnit.MINUTES);
    }

    private void verifyTable() {
        try {
            jdbc.queryForList("SELECT event_id FROM tb_processed_event WHERE 1 = 0");
        } catch (DataAccessException e) {
            throw new IllegalStateException("Kafka 중복 처리 방지에 필요한 tb_processed_event 표를 읽을 수 없습니다. "
                    + "nova-messaging 의 nova/messaging/processed-event.sql 을 서비스 DB에 실행하세요. "
                    + "(로컬은 nova.kafka.idempotency.initialize-schema=true 로 자동 생성)", e);
        }
    }

    private void clean() {
        try {
            int deleted = store.deleteProcessedBefore(LocalDateTime.now().minus(properties.retention()));
            log.info("[nova-messaging] 오래된 이벤트 처리 기록 {}건 삭제", deleted);
        } catch (Exception e) {
            log.warn("[nova-messaging] 이벤트 처리 기록 정리 실패 (내일 다시 시도)", e); // 예외가 나가면 예약이 끊긴다
        }
    }

    @Override
    public void stop() {
        if (cleaner != null) {
            cleaner.shutdownNow();
            cleaner = null;
        }
    }

    @Override
    public boolean isRunning() {
        return cleaner != null;
    }

    /** Kafka 리스너 컨테이너(Integer.MAX_VALUE - 100)보다 먼저 시작한다 */
    @Override
    public int getPhase() {
        return 0;
    }
}
