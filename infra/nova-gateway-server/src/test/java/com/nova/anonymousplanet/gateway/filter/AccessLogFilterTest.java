package com.nova.anonymousplanet.gateway.filter;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class AccessLogFilterTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger("access.log");
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @BeforeEach
    void setUp() {
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(logs);
    }

    @Test
    @DisplayName("접속 기록에는 주소와 결과를 남기고, 검색 조건(이름 등)은 남기지 않는다")
    void logsWithoutQuery() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/member/v1/admin/members?name=홍길동&nickname=secretNick"));
        exchange.getResponse().setStatusCode(HttpStatus.OK);

        new AccessLogFilter().filter(exchange, e -> Mono.empty()).block();

        assertThat(logs.list).hasSize(1);
        ILoggingEvent event = logs.list.getFirst();
        String everything = event.getFormattedMessage() + Arrays.toString(event.getArgumentArray());
        assertThat(everything).contains("GET", "/api/member/v1/admin/members", "200")
                .doesNotContain("홍길동", "secretNick", "name=", "%ED%99%8D");
    }
}
