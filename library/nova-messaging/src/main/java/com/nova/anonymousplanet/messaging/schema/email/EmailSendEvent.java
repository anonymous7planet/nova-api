package com.nova.anonymousplanet.messaging.schema.email;


import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.email
 * fileName : EmailSendEvent
 * author : Jinhong Min
 * date : 2026-02-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-06      Jinhong Min      최초 생성
 * ==============================================
 */
public record EmailSendEvent(
        Long recipientId,
        String email,
        String templatePath,   // 템플릿 파일 위치 (EmailTemplate.getPath())
        Map<String, Object> variables,
        List<EmailAttachment> attachments,
        List<InlineImage> inlineImages
) {}
