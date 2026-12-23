package com.nova.anonymousplanet.messaging.configuration;

import com.nova.anonymousplanet.messaging.producer.outbox.JdbcOutboxStore;
import com.nova.anonymousplanet.messaging.producer.outbox.KafkaOutboxMessageSender;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxMessageSender;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxPayloadProtector;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxRelay;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxTraceParent;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.configuration
 * fileName : NovaKafkaOutboxAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * Outbox(보낼 편지함) 자동 설정. nova.kafka.outbox.enabled=true 이고 DB가 있는 서비스에서만 켜진다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@AutoConfiguration(after = NovaKafkaAutoConfiguration.class, afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration"})
@ConditionalOnClass(JdbcOperations.class)
@ConditionalOnProperty(prefix = "nova.kafka.outbox", name = "enabled")
@ConditionalOnSingleCandidate(DataSource.class)
@EnableConfigurationProperties(NovaKafkaOutboxProperties.class)
public class NovaKafkaOutboxAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JdbcOutboxStore outboxStore(DataSource dataSource, PlatformTransactionManager transactionManager) {
        TransactionTemplate claimTransaction = new TransactionTemplate(transactionManager);
        claimTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // MySQL 기본값(REPEATABLE READ)은 행 사이의 틈까지 잠가 새 이벤트 저장을 막을 수 있다
        claimTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return new JdbcOutboxStore(new JdbcTemplate(dataSource), claimTransaction);
    }

    @Bean
    @ConditionalOnMissingBean
    public OutboxEventPublisher outboxEventPublisher(JdbcOutboxStore store, JsonMapper jsonMapper,
                                                     ObjectProvider<OutboxPayloadProtector> protector,
                                                     ObjectProvider<OutboxTraceParent> traceParent) {
        return new OutboxEventPublisher(store, jsonMapper,
                protector.getIfAvailable(() -> OutboxPayloadProtector.NONE),
                traceParent.getIfAvailable(() -> () -> null));
    }

    @Bean
    @ConditionalOnMissingBean
    public OutboxMessageSender outboxMessageSender(KafkaProperties kafkaProperties) {
        return new KafkaOutboxMessageSender(kafkaProperties.buildProducerProperties());
    }

    @Bean
    @ConditionalOnMissingBean
    public OutboxRelay outboxRelay(JdbcOutboxStore store, OutboxMessageSender sender,
                                   ObjectProvider<OutboxPayloadProtector> protector,
                                   NovaKafkaOutboxProperties properties) {
        return new OutboxRelay(store, sender, protector.getIfAvailable(() -> OutboxPayloadProtector.NONE), properties);
    }

    /** 분산 추적을 쓰는 서비스에서만 추적 번호를 함께 저장한다 */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({Tracer.class, Propagator.class})
    static class TracingConfiguration {

        @Bean
        @ConditionalOnMissingBean
        OutboxTraceParent outboxTraceParent(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
            return () -> {
                Tracer currentTracer = tracer.getIfAvailable();
                Propagator currentPropagator = propagator.getIfAvailable();
                Span span = currentTracer == null ? null : currentTracer.currentSpan();
                if (span == null || currentPropagator == null) {
                    return null;
                }
                Map<String, String> headers = new HashMap<>();
                currentPropagator.inject(span.context(), headers, Map::put);
                return headers.get(OutboxTraceParent.HEADER);
            };
        }
    }
}
