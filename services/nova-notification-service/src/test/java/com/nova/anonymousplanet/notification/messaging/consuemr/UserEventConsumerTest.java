package com.nova.anonymousplanet.notification.messaging.consuemr;

import com.nova.anonymousplanet.messaging.topic.UserTopic;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.expression.ParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.kafka.annotation.KafkaListener;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * UserEventConsumer의 @KafkaListener 토픽 SpEL이 실제 UserTopic을 가리키는지 확인한다.
 * (잘못된 패키지를 쓰면 서비스가 시작되지 않는다)
 */
class UserEventConsumerTest {

    private static String resolveTopic(String methodName) throws Exception {
        Method method = UserEventConsumer.class.getMethod(methodName, com.nova.anonymousplanet.messaging.event.NovaEvent.class);
        String expression = method.getAnnotation(KafkaListener.class).topics()[0];
        return new SpelExpressionParser()
                .parseExpression(expression, ParserContext.TEMPLATE_EXPRESSION)
                .getValue(new StandardEvaluationContext(), String.class);
    }

    @Test
    @DisplayName("회원가입 리스너는 UserTopic.REGISTERED 토픽을 구독한다")
    void registeredTopic() throws Exception {
        assertThat(resolveTopic("onUserRegistered")).isEqualTo(UserTopic.REGISTERED.getTopic());
    }

    @Test
    @DisplayName("프로필 수정 리스너는 UserTopic.PROFILE_UPDATED 토픽을 구독한다")
    void profileUpdatedTopic() throws Exception {
        assertThat(resolveTopic("onUserProfileUpdated")).isEqualTo(UserTopic.PROFILE_UPDATED.getTopic());
    }
}
