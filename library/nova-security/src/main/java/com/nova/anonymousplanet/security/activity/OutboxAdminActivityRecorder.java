package com.nova.anonymousplanet.security.activity;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent;
import com.nova.anonymousplanet.messaging.topic.AdminActivityTopic;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Instant;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : OutboxAdminActivityRecorder
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 활동을 자기 DB 의 Outbox 에 저장한다. OutboxRelay 가 Kafka 로 auth 에 보낸다 (Kafka 가 꺼져 있어도 사라지지 않는다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class OutboxAdminActivityRecorder implements AdminActivityRecorder {

    private final OutboxEventPublisher outboxEventPublisher;
    private final TransactionOperations transaction;

    @Override
    public void record(AdminActivityRecord activity) {
        UserInfo user = activity.user();
        if (user == null || user.userRole() == null || user.userRole() == UserRoleCode.USER) {
            return;
        }
        AdminActivityEvent event = new AdminActivityEvent(Instant.now(), user.userUuid(), user.userRole(),
                activity.action(), activity.actionName(), activity.target(), activity.reason(), activity.changes(),
                activity.method(), activity.path(), activity.status(), activity.errorCode(), activity.ipAddress());
        // 요청의 트랜잭션은 이미 끝났으므로 새로 연다
        transaction.executeWithoutResult(status -> outboxEventPublisher.publish(NovaEvent.of(AdminActivityTopic.RECORDED, event)));
    }
}
