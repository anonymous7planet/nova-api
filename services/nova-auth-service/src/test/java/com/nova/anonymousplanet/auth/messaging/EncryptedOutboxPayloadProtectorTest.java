package com.nova.anonymousplanet.auth.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.persistence.crypto.EncryptionProperties;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Outbox에 저장하는 이벤트 암호화 (키·salt는 테스트 전용 값) */
class EncryptedOutboxPayloadProtectorTest {

    private final EncryptedOutboxPayloadProtector protector = new EncryptedOutboxPayloadProtector(
            new EncryptionProvider(new EncryptionProperties("test-encryption-key-0123456789ab", "test-salt-0123456789", List.of())));

    @Test
    @DisplayName("저장하는 값에는 이메일이 보이지 않고, 되돌리면 원래 내용과 같다")
    void encryptsAndRestores() {
        String payload = "{\"email\":\"user@example.com\",\"name\":\"홍길동\"}";

        String stored = protector.protect(payload);

        assertThat(stored).doesNotContain("user@example.com").doesNotContain("홍길동");
        assertThat(protector.restore(stored)).isEqualTo(payload);
    }
}
