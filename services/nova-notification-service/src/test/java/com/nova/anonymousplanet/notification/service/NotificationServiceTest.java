package com.nova.anonymousplanet.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nova.anonymousplanet.core.constant.NotificationStatusCode;
import com.nova.anonymousplanet.core.constant.NotificationTypeCode;
import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.dto.v1.SenderDto;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import com.nova.anonymousplanet.notification.provider.NotificationProvider;
import com.nova.anonymousplanet.notification.provider.NotificationProviderFactory;
import com.nova.anonymousplanet.notification.repository.EmailHistoryRepository;
import com.nova.anonymousplanet.notification.template.EmailTemplateRenderer;
import com.nova.anonymousplanet.notification.template.RenderedEmail;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 템플릿 DB 없이 파일만으로 발송하고, 이력에 그때의 제목을 남기는지 확인한다.
 */
class NotificationServiceTest {

    private final NotificationProviderFactory providerFactory = mock(NotificationProviderFactory.class);
    private final EmailHistoryRepository historyRepository = mock(EmailHistoryRepository.class);
    private final EmailTemplateRenderer renderer = mock(EmailTemplateRenderer.class);
    private final NotificationService service = new NotificationService(providerFactory, historyRepository, renderer);

    @Test
    @DisplayName("만들어진 제목과 본문으로 발송하고, 이력에 템플릿 위치와 제목을 저장한다")
    @SuppressWarnings("unchecked")
    void sendsAndSavesHistory() {
        Map<String, Object> variables = Map.of("code", "1");
        NotificationProvider<EmailPayload> provider = mock(NotificationProvider.class);
        when(renderer.render("event/event-1", variables)).thenReturn(new RenderedEmail("봄 할인", "<p>본문</p>"));
        when(providerFactory.<EmailPayload>getProvider(NotificationTypeCode.EMAIL)).thenReturn(provider);

        service.sendEmail(null, "a@example.com", "event/event-1", variables, List.of(), List.of());

        ArgumentCaptor<SenderDto<EmailPayload>> sent = ArgumentCaptor.forClass(SenderDto.class);
        verify(provider).send(sent.capture());
        assertThat(sent.getValue().payload().subject()).isEqualTo("봄 할인");
        assertThat(sent.getValue().payload().html()).isEqualTo("<p>본문</p>");

        ArgumentCaptor<EmailHistoryEntity> history = ArgumentCaptor.forClass(EmailHistoryEntity.class);
        verify(historyRepository).save(history.capture());
        assertThat(history.getValue().getTemplatePath()).isEqualTo("event/event-1");
        assertThat(history.getValue().getSubject()).isEqualTo("봄 할인");
        assertThat(history.getValue().getStatus()).isEqualTo(NotificationStatusCode.SUCCESS);
    }
}
