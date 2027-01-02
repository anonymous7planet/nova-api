package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.repository.UserPrivacyRepository;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : NameHashInitializer
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 이름 해시가 생기기 전에 가입한 회원의 값을 채운다. 여러 번 해도 결과가 같다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NameHashInitializer {

    static final int BATCH = 500;

    private final UserPrivacyRepository userPrivacyRepository;
    private final EncryptionProvider encryptionProvider;

    @EventListener(ApplicationReadyEvent.class)
    public void fill() {
        long lastId = 0;
        int filled = 0;
        List<UserPrivacyRepository.Name> rows;
        while (!(rows = userPrivacyRepository.findWithoutNameHash(lastId, Limit.of(BATCH))).isEmpty()) {
            for (UserPrivacyRepository.Name row : rows) {
                try {
                    userPrivacyRepository.fillNameHash(row.userId(), encryptionProvider.hashForSearch(encryptionProvider.decrypt(row.name()).strip()));
                    filled++;
                } catch (RuntimeException e) { // 한 회원의 값이 깨졌어도 나머지는 채운다. 그 회원은 이름 검색에만 나오지 않는다
                    log.warn("이름 해시 채우기 실패 userId={}", row.userId(), e);
                }
            }
            lastId = rows.getLast().userId();
        }
        if (filled > 0) {
            log.info("이름 해시를 채운 회원 수 {}", filled);
        }
    }
}
