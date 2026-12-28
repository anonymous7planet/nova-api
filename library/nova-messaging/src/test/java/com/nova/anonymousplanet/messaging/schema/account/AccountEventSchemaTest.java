package com.nova.anonymousplanet.messaging.schema.account;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.topic.AccountTopic;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.account
 * fileName : AccountEventSchemaTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 계정 이벤트의 모양과 토픽 이름
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class AccountEventSchemaTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Instant NOW = Instant.parse("2026-12-28T01:02:03.456789Z");

    @Test
    @DisplayName("JSON 으로 바꿨다가 되돌려도 같은 값이고, 순서를 비교할 시각이 잘리지 않는다")
    void roundTrip() {
        var status = NovaEvent.of(AccountTopic.STATUS_CHANGED, new AccountStatusChangedEvent(1L, UserStatusCode.WITHDRAWN, LocalDateTime.of(2026, 12, 28, 10, 0), NOW));
        assertThat(JSON.readValue(JSON.writeValueAsString(status), new TypeReference<NovaEvent<AccountStatusChangedEvent>>() { })).isEqualTo(status);

        var login = NovaEvent.of(AccountTopic.LOGGED_IN, new AccountLoggedInEvent(1L, LocalDateTime.of(2026, 12, 28, 10, 0)));
        assertThat(JSON.readValue(JSON.writeValueAsString(login), new TypeReference<NovaEvent<AccountLoggedInEvent>>() { })).isEqualTo(login);

        var address = NovaEvent.of(AccountTopic.ADDRESS_CHANGED, new AccountAddressChangedEvent(1L, "enc-city", "hash", "enc-district", NOW));
        assertThat(JSON.readValue(JSON.writeValueAsString(address), new TypeReference<NovaEvent<AccountAddressChangedEvent>>() { })).isEqualTo(address);
        assertThat(address.toString()).as("로그에 주소가 남지 않는다").doesNotContain("enc-city", "hash", "enc-district");
    }

    @Test
    @DisplayName("토픽 이름")
    void topics() {
        assertThat(AccountTopic.values()).extracting(AccountTopic::getTopic)
                .containsExactly("nova.account.status-change.v1", "nova.account.login.v1", "nova.account.address-change.v1");
    }
}
