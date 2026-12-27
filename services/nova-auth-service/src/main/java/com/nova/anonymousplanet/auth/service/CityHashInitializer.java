package com.nova.anonymousplanet.auth.service;

import org.springframework.transaction.support.TransactionOperations;
import org.springframework.context.ApplicationEventPublisher;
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
 * fileName : CityHashInitializer
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 시/도 해시가 생기기 전에 가입한 회원의 값을 채운다. 여러 번 해도 결과가 같다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CityHashInitializer {

    static final int BATCH = 500;

    private final UserPrivacyRepository userPrivacyRepository;
    private final EncryptionProvider encryptionProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionOperations transaction;

    @EventListener(ApplicationReadyEvent.class)
    public void fill() {
        long lastId = 0;
        int filled = 0;
        List<UserPrivacyRepository.City> rows;
        while (!(rows = userPrivacyRepository.findWithoutCityHash(lastId, Limit.of(BATCH))).isEmpty()) {
            for (UserPrivacyRepository.City row : rows) {
                try {
                    String hash = encryptionProvider.hashForSearch(encryptionProvider.decrypt(row.city()));
                    transaction.executeWithoutResult(status -> { // 회원 쪽 사본과 함께 저장한다
                        userPrivacyRepository.fillCityHash(row.userId(), row.city(), hash);
                        eventPublisher.publishEvent(new AccountEvent.CityHashFilled(row.userId(), row.city(), hash));
                    });
                    filled++;
                } catch (RuntimeException e) { // 한 회원의 값이 깨졌어도 나머지는 채운다. 그 회원은 사는 곳 조건에만 나오지 않는다
                    log.warn("시/도 해시 채우기 실패 userId={}", row.userId(), e);
                }
            }
            lastId = rows.getLast().userId();
        }
        if (filled > 0) {
            log.info("시/도 해시를 채운 회원 수 {}", filled);
        }
    }
}
