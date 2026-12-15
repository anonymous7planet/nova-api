package com.nova.anonymousplanet.notification.messaging.consuemr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.messaging.topic.EmailTopic;
import com.nova.anonymousplanet.notification.service.NotificationService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.expression.ParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.kafka.annotation.KafkaListener;

class EmailEventConsumerTest {

    @Test
    @DisplayName("메일 발송 요청 토픽을 구독한다")
    void topic() throws Exception {
        String expression = EmailEventConsumer.class.getMethod("onSendRequested", NovaEvent.class)
                .getAnnotation(KafkaListener.class).topics()[0];

        assertThat(new SpelExpressionParser().parseExpression(expression, ParserContext.TEMPLATE_EXPRESSION)
                .getValue(String.class)).isEqualTo(EmailTopic.SEND_REQUESTED.getTopic());
    }

    @Test
    @DisplayName("요청에 담긴 템플릿 위치와 값을 그대로 발송에 넘긴다")
    void delegatesToService() {
        NotificationService service = mock(NotificationService.class);
        EmailSendEvent payload = new EmailSendEvent(
                1L, "a@example.com", "member/verify-code", Map.of("code", "123456"), List.of(), List.of());

        new EmailEventConsumer(service, new EventProcessHandler())
                .onSendRequested(NovaEvent.of(EmailTopic.SEND_REQUESTED, payload));

        verify(service).sendEmail(1L, "a@example.com", "member/verify-code",
                Map.of("code", "123456"), List.of(), List.of());
    }
}
