package com.nova.anonymousplanet.auth.messaging;

import com.nova.anonymousplanet.messaging.producer.outbox.OutboxPayloadProtector;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.messaging
 * fileName : EncryptedOutboxPayloadProtector
 * author : Jinhong Min
 * date : 2026-12-23
 * description :
 * Outbox에 저장하는 이벤트를 암호화한다.
 * 가입 이벤트에는 이메일이 들어 있다. 회원 표에서 암호화하는 값을 이 표에만 원문으로 남기지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class EncryptedOutboxPayloadProtector implements OutboxPayloadProtector {

    private final EncryptionProvider encryptionProvider;

    @Override
    public String protect(String payload) {
        return encryptionProvider.encrypt(payload);
    }

    @Override
    public String restore(String stored) {
        return encryptionProvider.decrypt(stored);
    }
}
