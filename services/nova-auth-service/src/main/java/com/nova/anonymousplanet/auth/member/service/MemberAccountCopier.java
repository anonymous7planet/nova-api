package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.service.AccountEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberAccountCopier
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 계정이 바뀌면 프로필에 있는 계정 사본을 같은 트랜잭션에서 맞춘다.
 * 읽어 둔 값과 비교하지 않고 항상 DB 에 바로 쓴다. 동시에 바뀌어도 원본과 사본의 마지막 값이 같다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class MemberAccountCopier {

    private final UserProfileRepository userProfileRepository;

    /** MANDATORY: 계정과 따로 저장되지 않도록, 트랜잭션 밖에서 올리면 오류가 난다 */
    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void copy(AccountEvent event) {
        switch (event) {
            case AccountEvent.StatusChanged e -> userProfileRepository.copyStatus(e.userId(), e.status(), e.withdrawnAt());
            case AccountEvent.Reported e -> userProfileRepository.copyReport(e.userId());
            case AccountEvent.LoggedIn e -> userProfileRepository.copyLastLogin(e.userId(), e.lastLoginAt());
            case AccountEvent.AddressChanged e -> userProfileRepository.copyAddress(e.userId(), e.city(), e.cityHash(), e.district());
            case AccountEvent.CityHashFilled e -> userProfileRepository.copyCityHash(e.userId(), e.city(), e.cityHash());
        }
    }
}
