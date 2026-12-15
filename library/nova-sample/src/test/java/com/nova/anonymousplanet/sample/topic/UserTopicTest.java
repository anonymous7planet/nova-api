package com.nova.anonymousplanet.sample.topic;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UserTopicTest {

    @Test
    @DisplayName("회원 토픽 이름은 바뀌지 않는다 (보내는 서비스와 받는 서비스가 같은 이름을 쓴다)")
    void topicNames() {
        assertThat(UserTopic.REGISTERED.getTopic()).isEqualTo("nova.user.registration.v1");
        assertThat(UserTopic.PROFILE_UPDATED.getTopic()).isEqualTo("nova.user.profile-update.v1");
    }
}
