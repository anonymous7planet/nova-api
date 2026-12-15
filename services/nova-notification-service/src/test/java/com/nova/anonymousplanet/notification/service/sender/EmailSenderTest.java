package com.nova.anonymousplanet.notification.service.sender;

import com.nova.anonymousplanet.messaging.schema.email.EmailAttachment;
import com.nova.anonymousplanet.notification.configuration.EmailProperties;
import com.nova.anonymousplanet.notification.model.EmailPayload;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class EmailSenderTest {

    private static final String EMAIL = "gildong@example.com";

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailProperties properties = mock(EmailProperties.class);
    private final EmailPayload payload = mock(EmailPayload.class);

    private EmailSender sender() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        when(properties.getFrom()).thenReturn("noreply@example.com");
        when(payload.to()).thenReturn(EMAIL);
        when(payload.subject()).thenReturn("제목");
        when(payload.html()).thenReturn("<p>본문</p>");
        when(payload.attachments()).thenReturn(null);
        when(payload.inlineImages()).thenReturn(null);
        return new EmailSender(mailSender, properties);
    }

    @Test
    @DisplayName("발송 성공 로그에 이메일 주소를 가려서 남긴다")
    void successLogMasked(CapturedOutput output) {
        sender().send(payload);

        assertThat(output).contains("gi****@example.com").doesNotContain(EMAIL);
    }

    @Test
    @DisplayName("발송 실패 로그에도 이메일 주소를 남기지 않는다 (메일 서버 오류 문구 포함)")
    void failureLogMasked(CapturedOutput output) {
        EmailSender sender = sender();
        doThrow(new MailSendException("rejected " + EMAIL)).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> sender.send(payload))
                .isInstanceOf(RuntimeException.class)
                .hasNoCause()
                .hasMessageContaining("MailSendException: rejected gi****@example.com")
                .hasMessageNotContaining(EMAIL);
        assertThat(output).contains("gi****@example.com").doesNotContain(EMAIL);
    }

    @Test
    @DisplayName("첨부파일이 너무 크면 영구 실패로 구분할 수 있도록 IllegalArgumentException 을 그대로 던진다")
    void tooLargeAttachment() {
        EmailSender sender = sender();
        when(payload.attachments()).thenReturn(List.of(new EmailAttachment("a.txt", new byte[10], "text/plain")));

        assertThatThrownBy(() -> sender.send(payload)).isExactlyInstanceOf(IllegalArgumentException.class);
    }
}
