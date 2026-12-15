package com.nova.anonymousplanet.gateway.configuration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : CircuitBreakerConfiguration
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 서킷 브레이커의 상태가 바뀔 때(끊김·시험·복구) 로그를 한 번씩 남긴다.
 * - CLOSED: 정상 연결, OPEN: 끊김, HALF_OPEN: 몇 건만 보내 보는 중
 * - 기준 값은 application.yml 의 resilience4j.* 에 있다. 필터는 GatewayRouteConfiguration 에서 라우트마다 붙인다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Configuration
public class CircuitBreakerConfiguration {

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerStateLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                logTransitions(event.getAddedEntry());
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
                // 남길 것이 없다
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
                logTransitions(event.getNewEntry());
            }
        };
    }

    private static void logTransitions(CircuitBreaker circuitBreaker) {
        circuitBreaker.getEventPublisher().onStateTransition(event ->
                log.warn("[CircuitBreaker] {} 상태 변경: {} -> {}", event.getCircuitBreakerName(),
                        event.getStateTransition().getFromState(), event.getStateTransition().getToState()));
    }
}
