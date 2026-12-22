

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaIdempotencyAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.consumer.idempotency.IdempotentEventExecutor;
import com.nova.anonymousplanet.messaging.consumer.idempotency.JdbcProcessedEventStore;
import com.nova.anonymousplanet.messaging.consumer.idempotency.ProcessedEventMaintenance;
import com.nova.anonymousplanet.messaging.consumer.idempotency.ProcessedEventStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

/**
 * Kafka 중복 처리 방지. DB(DataSource)와 트랜잭션 관리자가 있는 서비스에서만 켜진다.
 * EventProcessHandler와 AbstractEventConsumer가 IdempotentEventExecutor 빈이 있으면 사용한다.
 */
@AutoConfiguration(afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration"})
@ConditionalOnClass({JdbcOperations.class, KafkaListenerEndpointRegistry.class})
@ConditionalOnProperty(prefix = "nova.kafka.idempotency", name = "enabled", matchIfMissing = true)
@ConditionalOnSingleCandidate(DataSource.class)
@EnableConfigurationProperties(NovaKafkaIdempotencyProperties.class)
public class NovaKafkaIdempotencyAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(ProcessedEventStore.class)
    public JdbcProcessedEventStore processedEventStore(DataSource dataSource) {
        return new JdbcProcessedEventStore(new JdbcTemplate(dataSource));
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnSingleCandidate(PlatformTransactionManager.class)
    public IdempotentEventExecutor idempotentEventExecutor(ProcessedEventStore store,
                                                           PlatformTransactionManager transactionManager) {
        return new IdempotentEventExecutor(store, new TransactionTemplate(transactionManager));
    }

    /** 다른 저장소(ProcessedEventStore 빈)를 쓰면 표가 필요 없으므로 등록하지 않는다 */
    @Bean
    @ConditionalOnSingleCandidate(JdbcProcessedEventStore.class)
    public ProcessedEventMaintenance processedEventMaintenance(KafkaListenerEndpointRegistry listenerRegistry,
                                                               DataSource dataSource, ProcessedEventStore store,
                                                               NovaKafkaIdempotencyProperties properties) {
        return new ProcessedEventMaintenance(listenerRegistry, dataSource, new JdbcTemplate(dataSource), store, properties);
    }
}
