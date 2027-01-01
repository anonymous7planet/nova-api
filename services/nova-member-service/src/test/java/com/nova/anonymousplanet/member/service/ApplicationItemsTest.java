package com.nova.anonymousplanet.member.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 항목별 해시 비교 */
class ApplicationItemsTest {

    @Test
    @DisplayName("값이 다른 항목만 알려 주고, 비교할 기록이 없으면 null, 나중에 늘린 항목은 세지 않는다")
    void changed() {
        assertThat(ApplicationItems.changed("NICKNAME=a;PHOTO=b", "NICKNAME=a;PHOTO=c;JOB=d")).containsExactly("PHOTO");
        assertThat(ApplicationItems.changed("NICKNAME=a", "NICKNAME=a")).isEmpty();
        assertThat(ApplicationItems.changed(null, "NICKNAME=a")).isNull();
    }
}
