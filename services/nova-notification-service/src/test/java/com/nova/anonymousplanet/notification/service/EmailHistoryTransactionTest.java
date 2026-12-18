package com.nova.anonymousplanet.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nova.anonymousplanet.notification.constant.NotificationStatusCode;
import com.nova.anonymousplanet.notification.constant.NotificationTypeCode;
import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import com.nova.anonymousplanet.notification.provider.NotificationProvider;
import com.nova.anonymousplanet.notification.provider.NotificationProviderFactory;
import com.nova.anonymousplanet.notification.repository.EmailHistoryRepository;
import com.nova.anonymousplanet.notification.template.EmailTemplateRenderer;
import com.nova.anonymousplanet.notification.template.RenderedEmail;
import com.nova.anonymousplanet.notification.integration.NotificationDbTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Kafka 구독 처리처럼 바깥 트랜잭션이 취소돼도 발송 이력이 남는지 진짜 MySQL 로 확인한다.
 * - 테이블은 서비스와 같은 Flyway SQL 로 만든다. Docker 가 꺼져 있으면 건너뛴다.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        classes = EmailHistoryTransactionTest.TestConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.main.banner-mode=off")
class EmailHistoryTransactionTest {

    @Container
    static final MySQLContainer MYSQL = NotificationDbTestSupport.mysql();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        for (String property : NotificationDbTestSupport.PROPERTIES) {
            String[] keyValue = property.split("=", 2);
            registry.add(keyValue[0], () -> keyValue[1]);
        }
        NotificationDbTestSupport.connect(registry, MYSQL);
    }

    @Configuration
    @Import({NotificationDbTestSupport.JpaConfig.class, NotificationService.class, EmailHistoryRecorder.class})
    static class TestConfig {
    }

    private static final String EMAIL = "gildong@example.com";

    @MockitoBean private NotificationProviderFactory providerFactory;
    @MockitoBean private EmailTemplateRenderer renderer;

    @Autowired private NotificationService service;
    @Autowired private EmailHistoryRepository repository;
    @Autowired private PlatformTransactionManager transactionManager;

    @SuppressWarnings("unchecked")
    private final NotificationProvider<EmailPayload> provider = mock(NotificationProvider.class);

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(renderer.render(any(), any())).thenReturn(new RenderedEmail("제목", "<p>본문</p>"));
        when(providerFactory.<EmailPayload>getProvider(NotificationTypeCode.EMAIL)).thenReturn(provider);
    }

    /** IdempotentEventExecutor 처럼 바깥 트랜잭션 안에서 발송한다 */
    private void sendInOuterTransaction() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status ->
                service.sendEmail(1L, EMAIL, "member/welcome", Map.of("email", EMAIL), List.of(), List.of()));
    }

    @Test
    @DisplayName("발송이 실패해 바깥 트랜잭션이 취소돼도 실패 이력과 이유가 남는다")
    void failureHistoryRemains() {
        doThrow(new RuntimeException("smtp down")).when(provider).send(any());

        assertThatThrownBy(this::sendInOuterTransaction).hasMessage("smtp down");

        assertThat(repository.findAll()).singleElement().satisfies(history -> {
            assertThat(history.getStatus()).isEqualTo(NotificationStatusCode.FAILED);
            assertThat(history.getErrorMessage()).isEqualTo("smtp down");
            assertThat(history.getRetryCount()).isEqualTo(1);
            assertThat(history.getSentAt()).isNull();
        });
    }

    @Test
    @DisplayName("잘못된 인자 오류는 영구 실패로 남는다")
    void permanentFailure() {
        doThrow(new IllegalArgumentException("Attachment too large")).when(provider).send(any());

        assertThatThrownBy(this::sendInOuterTransaction).isInstanceOf(IllegalArgumentException.class);

        assertThat(repository.findAll()).singleElement()
                .extracting(EmailHistoryEntity::getStatus).isEqualTo(NotificationStatusCode.VALIDATION_FAILED);
    }

    @Test
    @DisplayName("발송에 성공하면 성공 이력이 남는다")
    void success() {
        sendInOuterTransaction();

        assertThat(repository.findAll()).singleElement().satisfies(history -> {
            assertThat(history.getStatus()).isEqualTo(NotificationStatusCode.SUCCESS);
            assertThat(history.getSentAt()).isNotNull();
            assertThat(history.getRecipientEmail()).isEqualTo(EMAIL);
        });
    }
}
