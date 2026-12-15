package com.nova.anonymousplanet.notification.provider;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.nova.anonymousplanet.notification.dto.v1.SenderDto;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import com.nova.anonymousplanet.notification.service.sender.EmailSender;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.MapPropertySource;
import org.springframework.retry.annotation.EnableRetry;

class EmailNotificationProviderTest {

    @Configuration
    @EnableRetry(proxyTargetClass = true)
    static class RetryConfig {
        @Bean
        static PropertySourcesPlaceholderConfigurer placeholders() {
            return new PropertySourcesPlaceholderConfigurer();
        }

        @Bean
        EmailSender emailSender() {
            return mock(EmailSender.class);
        }

        @Bean
        EmailNotificationProvider emailNotificationProvider(EmailSender emailSender) {
            return new EmailNotificationProvider(emailSender);
        }
    }

    @Test
    @DisplayName("나중에 재시도를 켜도, 모두 실패하면 예외를 던져 성공으로 기록되지 않는다")
    void recoverRethrows() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                    Map.of("nova.notification.email.retry.initial-delay", "1")));
            context.register(RetryConfig.class);
            context.refresh();
            EmailSender sender = context.getBean(EmailSender.class);
            doThrow(new RuntimeException("smtp down")).when(sender).send(any());
            SenderDto<EmailPayload> dto = new SenderDto<>(1L, "external",
                    new EmailPayload("a@example.com", "제목", "본문", List.of(), List.of()));

            assertThatThrownBy(() -> context.getBean(EmailNotificationProvider.class).send(dto)).hasMessage("smtp down");
            verify(sender, times(3)).send(any());
        }
    }
}
