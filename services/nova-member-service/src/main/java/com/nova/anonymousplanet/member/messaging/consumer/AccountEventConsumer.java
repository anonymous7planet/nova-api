package com.nova.anonymousplanet.member.messaging.consumer;

import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountAddressChangedEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountLoggedInEvent;
import com.nova.anonymousplanet.messaging.schema.account.AccountStatusChangedEvent;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * auth 가 알린 계정 변경을 프로필의 계정 사본에 반영한다.
 * 다시 보내는 동안 순서가 바뀔 수 있어, 이미 반영한 것보다 옛 메시지는 버린다(조건은 update 문에 있다).
 * 같은 메시지가 두 번 와도 결과는 같다. 프로필이 없으면 바꿀 것이 없다(만들 때 auth 에서 읽어 온다).
 */
@Component
@RequiredArgsConstructor
public class AccountEventConsumer {

    private final UserProfileRepository userProfileRepository;

    @Transactional
    @KafkaListener(topics = "#{T(com.nova.anonymousplanet.messaging.topic.AccountTopic).STATUS_CHANGED.getTopic()}", groupId = "${spring.kafka.consumer.group-id}")
    public void onStatusChanged(NovaEvent<AccountStatusChangedEvent> event) {
        AccountStatusChangedEvent e = event.payload();
        userProfileRepository.copyStatus(e.userId(), e.status(), e.withdrawnAt(), e.changedAt());
    }

    @Transactional
    @KafkaListener(topics = "#{T(com.nova.anonymousplanet.messaging.topic.AccountTopic).LOGGED_IN.getTopic()}", groupId = "${spring.kafka.consumer.group-id}")
    public void onLoggedIn(NovaEvent<AccountLoggedInEvent> event) {
        AccountLoggedInEvent e = event.payload();
        userProfileRepository.copyLastLogin(e.userId(), e.lastLoginAt());
        userProfileRepository.recordAccess(e.userId(), e.lastLoginAt());
        // 일시는 서버 시간대로 온다. 하루는 한국 시간으로 센다
        userProfileRepository.addAccessDay(e.userId(),
                e.lastLoginAt().atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneId.of("Asia/Seoul")).toLocalDate());
    }

    @Transactional
    @KafkaListener(topics = "#{T(com.nova.anonymousplanet.messaging.topic.AccountTopic).ADDRESS_CHANGED.getTopic()}", groupId = "${spring.kafka.consumer.group-id}")
    public void onAddressChanged(NovaEvent<AccountAddressChangedEvent> event) {
        AccountAddressChangedEvent e = event.payload();
        userProfileRepository.copyAddress(e.userId(), e.city(), e.cityHash(), e.district(), e.changedAt());
    }
}
