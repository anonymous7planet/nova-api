package com.nova.anonymousplanet.messaging.producer;

import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.schema.email.EmailAttachment;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import com.nova.anonymousplanet.messaging.topic.EmailTopic;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.producer
 * fileName : EmailEventProducer
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 메일 발송 요청기. 어느 서비스에서든 주입받아 쓴다. 실제 발송은 nova-notification-service가 한다.
 * <pre>
 * emailEventProducer.send("a@b.com", MemberEmail.VERIFY_CODE, Map.of("code", "123456"));
 * </pre>
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class EmailEventProducer {

    private final NovaEventPublisher novaEventPublisher;

    public void send(String email, EmailTemplate template, Map<String, Object> variables) {
        send(null, email, template, variables, List.of(), List.of());
    }

    /**
     * @param recipientId  받는 회원 ID (비회원이면 null)
     * @param attachments  첨부 파일. Kafka 메시지에 그대로 실리므로 작은 파일만 쓴다
     * @param inlineImages 본문에 넣을 이미지
     */
    public void send(Long recipientId, String email, EmailTemplate template, Map<String, Object> variables,
                     List<EmailAttachment> attachments, List<InlineImage> inlineImages) {
        template.validate(variables);

        EmailSendEvent payload = new EmailSendEvent(
                recipientId, email, template.getPath(), variables, attachments, inlineImages);
        NovaEvent<EmailSendEvent> event = NovaEvent.of(EmailTopic.SEND_REQUESTED, payload);
        novaEventPublisher.publish(event.topic(), event);
    }
}
