package com.nova.anonymousplanet.messaging.schema.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.messaging.producer.NovaEventPublisher;
import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import com.nova.anonymousplanet.messaging.schema.email.template.EventEmail;
import com.nova.anonymousplanet.messaging.schema.email.template.MemberEmail;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 메일 Enum과 발송 요청기 테스트
 */
class EmailEventProducerTest {

    private final NovaEventPublisher publisher = mock(NovaEventPublisher.class);
    private final EmailEventProducer producer = new EmailEventProducer(publisher);

    @Test
    @DisplayName("Enum으로 요청하면 템플릿 파일 위치와 값이 메일 토픽으로 발행된다")
    void publishesSendRequest() {
        producer.send("a@example.com", MemberEmail.VERIFY_CODE, Map.of("code", "123456"));

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(publisher).publish(eq("nova.email.send-request.v1"), captor.capture());
        EmailSendEvent payload = (EmailSendEvent) ((NovaEvent<?>) captor.getValue()).payload();
        assertThat(payload.email()).isEqualTo("a@example.com");
        assertThat(payload.templatePath()).isEqualTo("member/verify-code");
        assertThat(payload.variables()).containsEntry("code", "123456");
    }

    @Test
    @DisplayName("꼭 필요한 값이 빠지면 발행하지 않고 바로 예외를 던진다")
    void rejectsMissingVariable() {
        assertThatThrownBy(() -> producer.send("a@example.com", MemberEmail.VERIFY_CODE, Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("code");
        verify(publisher, never()).publish(any(), any());
    }

    @Test
    @DisplayName("모든 메일의 파일 위치는 규칙(소문자·숫자·하이픈)에 맞고 서로 겹치지 않는다")
    void pathsAreValidAndUnique() {
        List<String> paths = Stream.<EmailTemplate>concat(
                Stream.of(MemberEmail.values()), Stream.of(EventEmail.values())).map(EmailTemplate::getPath).toList();

        assertThat(paths).doesNotHaveDuplicates().allMatch(path -> path.matches("[a-z0-9-]+(/[a-z0-9-]+)*"));
    }
}
