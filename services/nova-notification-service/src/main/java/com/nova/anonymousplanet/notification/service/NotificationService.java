package com.nova.anonymousplanet.notification.service;

import com.nova.anonymousplanet.notification.constant.NotificationTypeCode;
import com.nova.anonymousplanet.messaging.schema.email.EmailAttachment;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.dto.v1.SenderDto;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import com.nova.anonymousplanet.notification.provider.NotificationProvider;
import com.nova.anonymousplanet.notification.provider.NotificationProviderFactory;
import com.nova.anonymousplanet.notification.template.EmailTemplateRenderer;
import com.nova.anonymousplanet.notification.template.RenderedEmail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.service.sender
 * fileName : NotificationService
 * author : Jinhong Min
 * date : 2026-02-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-06      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      발송이 실패해도 실패 이력이 남도록 이력을 별도 트랜잭션으로 저장
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationProviderFactory providerFactory;
    private final EmailHistoryRecorder emailHistoryRecorder;
    private final EmailTemplateRenderer emailTemplateRenderer;

    /**
     * 메일을 보내고 결과를 이력에 남긴다. 실패하면 이력을 남긴 뒤 예외를 다시 던진다 (Kafka 재시도·DLT 처리를 위해).
     *
     * @param templatePath 템플릿 파일 위치 (EmailTemplate.getPath(), 예: member/welcome)
     */
    public void sendEmail(Long recipientId, String email, String templatePath, Map<String, Object> variables, List<EmailAttachment> attachments, List<InlineImage> inlineImages) {
        // 1. 템플릿 파일에 값을 채워 제목과 본문을 만든다 (서버 폴더의 파일 → 없으면 기본 템플릿)
        RenderedEmail rendered = emailTemplateRenderer.render(templatePath, variables);

        // 2. 이력 생성 및 저장 (Long ID 전략 및 내부 UUID 생성 포함)
        EmailHistoryEntity history = emailHistoryRecorder.pending(EmailHistoryEntity.createPending(
                recipientId,
                email,
                templatePath,
                rendered.subject(),
                variables
        ));

        try {
            // 3. 발송용 Payload 구성 (Email 전용 데이터 캡슐화)
            EmailPayload payload = new EmailPayload(email, rendered.subject(), rendered.html(), attachments, inlineImages);

            // 4. SendDto 조립 (공통 식별자와 페이로드 결합)
            SenderDto<EmailPayload> sendDto = new SenderDto<>(
                    history.getId(),        // 내부 관리용 Long ID
                    history.getExternalId(), // 외부 노출용 String UUID
                    payload
            );

            // 5. 전략 패턴을 통한 발송 실행
            NotificationProvider<EmailPayload> sender = providerFactory.getProvider(NotificationTypeCode.EMAIL);
            sender.send(sendDto);

        } catch (IllegalArgumentException e) {
            // 잘못된 인자(첨부파일 용량 초과 등)는 영구 실패로 처리
            recordFailure(history, e, true);
            throw e;
        } catch (RuntimeException e) {
            // 그 외 일시적 오류는 재시도 가능 실패로 처리
            recordFailure(history, e, false);
            throw e;
        }

        // 6. 발송 성공 상태 업데이트
        recordSuccess(history);
    }

    private void recordFailure(EmailHistoryEntity history, RuntimeException cause, boolean permanent) {
        log.error("[NotificationService] Email dispatch failed for history: {}", history.getExternalId(), cause);
        try {
            emailHistoryRecorder.failed(history.getId(), cause.getMessage(), permanent);
        } catch (RuntimeException e) {
            cause.addSuppressed(e); // 이력 저장 오류가 원래 발송 실패 원인을 가리지 않도록 한다
        }
    }

    /** 이미 보낸 메일이므로 이력 저장이 실패해도 예외를 던지지 않는다 (던지면 재시도로 같은 메일이 또 나간다) */
    private void recordSuccess(EmailHistoryEntity history) {
        try {
            emailHistoryRecorder.success(history.getId());
        } catch (RuntimeException e) {
            log.error("[NotificationService] 메일은 보냈지만 성공 이력을 저장하지 못했습니다. history: {}", history.getExternalId(), e);
        }
    }
}
