package com.nova.anonymousplanet.notification.service.sender;

import com.nova.anonymousplanet.core.util.MaskingUtils;
import com.nova.anonymousplanet.messaging.schema.email.EmailAttachment;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.notification.configuration.EmailProperties;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import jakarta.activation.DataSource;
import jakarta.activation.FileDataSource;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.URLConnection;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.service.sender
 * fileName : EmailSenderService
 * author : Jinhong Min
 * date : 2026-02-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-06      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      로그에 수신 이메일 주소를 가려서 남김
 * 2026-12-15      Jinhong Min      실패 원인에서도 이메일 주소를 가리고, 잘못된 인자 오류는 그대로 전달
 * ==============================================
 */

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "nova.notification.email", name = "enabled", havingValue = "true")
public class EmailSender {

    private final JavaMailSender mailSender;
    private final EmailProperties emailProperties;

    public void send(EmailPayload payload) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    msg,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    "UTF-8"
            );

            // 1. 기본 정보 설정
            helper.setFrom(emailProperties.getFrom());
            helper.setTo(payload.to());
            helper.setSubject(payload.subject());

            // 2. 본문 (EmailTemplateRenderer가 값을 채운 HTML)
            helper.setText(payload.html(), true);

            // 3. 첨부파일 및 인라인 이미지
            attachFiles(helper, payload);
            attachImages(helper, payload);

            mailSender.send(msg);
            log.info("[EmailSenderService] Sent successfully to: {}", MaskingUtils.email(payload.to()));

        } catch (IllegalArgumentException e) {
            // 다시 보내도 소용없는 오류(첨부파일 용량 초과 등). 호출한 쪽이 구분할 수 있도록 그대로 던진다
            log.error("[EmailSenderService] Invalid email request to: {}. Error: {}", MaskingUtils.email(payload.to()), e.getMessage());
            throw e;
        } catch (Exception e) {
            String reason = maskedReason(e, payload.to());
            log.error("[EmailSenderService] Failed to send to: {}. Error: {}", MaskingUtils.email(payload.to()), reason);
            // 원래 예외(e)를 cause로 넘기지 않는다: 메일 서버 오류 문구에 주소가 들어 있어 로그와 DLT에 그대로 남는다
            RuntimeException failure = new RuntimeException("Email sending failed: " + reason);
            failure.setStackTrace(e.getStackTrace());
            throw failure;
        }
    }

    /** 가장 안쪽 원인의 종류와 문구. 문구 속 수신 주소는 가린다 */
    private static String maskedReason(Exception e, String to) {
        Throwable root = NestedExceptionUtils.getMostSpecificCause(e);
        String message = root.getMessage();
        if (message != null && to != null) {
            message = Pattern.compile(Pattern.quote(to), Pattern.CASE_INSENSITIVE).matcher(message)
                    .replaceAll(Matcher.quoteReplacement(MaskingUtils.email(to)));
        }
        return root.getClass().getSimpleName() + ": " + message;
    }

    private void attachFiles(MimeMessageHelper helper, EmailPayload payload) throws Exception {
        if (payload.attachments() == null) return;

        for (EmailAttachment att : payload.attachments()) {
            // 용량 체크 (Fail-Fast)
            if (att.data().length > emailProperties.getMaxAttachmentSize()) {
                throw new IllegalArgumentException("Attachment too large: " + att.fileName());
            }
            DataSource ds = new ByteArrayDataSource(att.data(), att.contentType());
            helper.addAttachment(att.fileName(), ds);
        }
    }

    private void attachImages(MimeMessageHelper helper, EmailPayload payload) throws Exception {
        if (payload.inlineImages() == null) return;

        for (InlineImage img : payload.inlineImages()) {
            DataSource ds = loadInlineImage(img.fileName());
            helper.addInline(img.contentId(), ds);
        }
    }

    private DataSource loadInlineImage(String imageName) throws IOException {
        // 1. 외부 파일 시스템 우선 탐색
        if (emailProperties.getExternalImagePath() != null) {
            File file = Paths.get(emailProperties.getExternalImagePath(), imageName).toFile();
            if (file.exists()) {
                return new FileDataSource(file);
            }
        }

        // 2. Classpath fallback (JAR 환경 대응을 위해 getInputStream 사용)
        ClassPathResource resource = new ClassPathResource("email/images/" + imageName);
        if (resource.exists()) {
            try (InputStream is = resource.getInputStream()) {
                byte[] data = is.readAllBytes();
                // 스트림을 통해 Content-Type 추측 (JAR 내부 파일 대응)
                String contentType = URLConnection.guessContentTypeFromStream(new ByteArrayInputStream(data));
                return new ByteArrayDataSource(data, contentType != null ? contentType : "image/png");
            }
        }

        throw new FileNotFoundException("Nova Email: Inline image not found -> " + imageName);
    }
}
