package com.nova.anonymousplanet.messaging.event;

import com.nova.anonymousplanet.messaging.schema.user.UserEvent;
import com.nova.anonymousplanet.messaging.topic.UserTopic;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 이벤트 봉투를 JSON으로 보냈다가 받는 쪽에서 그대로 되돌릴 수 있는지 확인
 */
class NovaEventTest {

    @Test
    @DisplayName("JSON으로 바꿨다가 되돌려도 같은 이벤트다")
    void roundTrip() {
        JsonMapper mapper = JsonMapper.builder().build();
        NovaEvent<UserEvent.Registered> event = NovaEvent.of(UserTopic.REGISTERED,
                new UserEvent.Registered("uuid-1", "user@example.com", LocalDateTime.of(2026, 12, 15, 10, 0)));

        NovaEvent<UserEvent.Registered> restored = mapper.readValue(
                mapper.writeValueAsString(event), new TypeReference<>() {
                });

        assertThat(restored).isEqualTo(event);
        assertThat(restored.topic()).isEqualTo("nova.user.registration.v1");
    }
}
