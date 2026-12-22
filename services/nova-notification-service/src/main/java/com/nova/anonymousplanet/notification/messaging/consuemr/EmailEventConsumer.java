package com.nova.anonymousplanet.notification.messaging.consuemr;

import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.messaging.consuemr
 * fileName : EmailEventConsumer
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 다른 서비스가 EmailEventProducer로 보낸 메일 발송 요청을 처리한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class EmailEventConsumer {

    private final NotificationService notificationService;
    private final EventProcessHandler eventProcessHandler;

    @KafkaListener(
            topics = "#{T(com.nova.anonymousplanet.messaging.topic.EmailTopic).SEND_REQUESTED.getTopic()}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onSendRequested(NovaEvent<EmailSendEvent> event) {
        eventProcessHandler.handle(event, () -> {
            EmailSendEvent payload = event.payload();
            notificationService.sendEmail(payload.recipientId(), payload.email(), payload.templatePath(),
                    payload.variables(), payload.attachments(), payload.inlineImages());
        });
    }
}
