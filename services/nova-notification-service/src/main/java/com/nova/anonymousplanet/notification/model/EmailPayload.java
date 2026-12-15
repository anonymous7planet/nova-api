package com.nova.anonymousplanet.notification.model;



import com.nova.anonymousplanet.messaging.schema.email.EmailAttachment;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.dto.sender
 * fileName : EmailPayloadDto
 * author : Jinhong Min
 * date : 2025-11-17
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-17      Jinhong Min      최초 생성
 * ==============================================
 */

public record EmailPayload(
        String to,
        String subject,
        String html,   // 값을 채운 본문
        List<EmailAttachment> attachments,
        List<InlineImage> inlineImages
) {
}
