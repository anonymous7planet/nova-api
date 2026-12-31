package com.nova.anonymousplanet.auth.signup.service;

import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.region.Regions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 직접 입력해 둔 사는 곳을 목록 값으로 옮긴다 (#202). 서버가 시작될 때 하고, 여러 번 해도 결과가 같다.
 * 옮길 수 없는 값은 그대로 두며 회원이 다시 고른다. 값은 로그에 남기지 않는다
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RegionNormalizer {

    private final UserRepository userRepository;
    private final UserAuthService userAuthService;
    private final EncryptionProvider encryptionProvider;

    @EventListener(ApplicationReadyEvent.class)
    public void normalizeAll() {
        int moved = 0;
        int failed = 0;
        for (UserRepository.StoredAddress stored : userRepository.findStoredAddresses()) {
            try {
                String city = encryptionProvider.decrypt(stored.getCity());
                String district = encryptionProvider.decrypt(stored.getDistrict());
                // 구·군을 정할 수 없어도 시·도 이름은 옮긴다 (이상형·검색이 새 이름으로 비교한다)
                Regions.Region region = Regions.normalize(city, district)
                        .orElseGet(() -> new Regions.Region(Regions.city(city), district));
                if (!(region.city().equals(city) && region.district().equals(district))) {
                    userAuthService.changeAddress(stored.getUserId(), region.city(), region.district());
                    moved++;
                }
            } catch (RuntimeException e) { // 한 회원 때문에 서버 시작이 막히지 않게
                log.warn("사는 곳 옮기기 실패 userId={} error={}", stored.getUserId(), e.getClass().getSimpleName());
                failed++;
            }
        }
        if (moved + failed > 0) {
            log.info("사는 곳을 목록 값으로 옮김 moved={}, failed={}", moved, failed);
        }
    }
}
