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

    @Test
    @DisplayName("이벤트마다 고유 번호가 다르고, 번호가 없는 이전 버전 메시지도 읽을 수 있다")
    void eventId() {
        assertThat(NovaEvent.of(UserTopic.REGISTERED, "a").eventId())
                .isNotBlank().isNotEqualTo(NovaEvent.of(UserTopic.REGISTERED, "a").eventId());

        NovaEvent<String> old = JsonMapper.builder().build().readValue(
                "{\"topic\":\"t\",\"payload\":\"p\",\"publishedAt\":\"2026-12-15T10:00:00\"}", new TypeReference<>() {
                });
        assertThat(old.eventId()).isNull();
        assertThat(old.payload()).isEqualTo("p");
    }
}
