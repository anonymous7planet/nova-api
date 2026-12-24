package com.nova.anonymousplanet.auth.messaging.consumer;

import com.nova.anonymousplanet.auth.service.AdminActivityService;
import com.nova.anonymousplanet.messaging.consumer.EventProcessHandler;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.messaging.consumer
 * fileName : AdminActivityConsumer
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 다른 서비스가 보낸 관리자 활동을 활동 기록 표에 저장한다. 같은 이벤트가 다시 와도 한 번만 저장한다 (tb_processed_event)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
public class AdminActivityConsumer {

    private final AdminActivityService adminActivityService;
    private final EventProcessHandler eventProcessHandler;

    @KafkaListener(
            topics = "#{T(com.nova.anonymousplanet.messaging.topic.AdminActivityTopic).RECORDED.getTopic()}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onRecorded(NovaEvent<AdminActivityEvent> event) {
        eventProcessHandler.handle(event, () -> adminActivityService.record(event.payload()));
    }
}
