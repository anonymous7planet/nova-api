package com.nova.anonymousplanet.member.constant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
 * fileName : LastActiveCodeTest
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 접속 표시 구간
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
class LastActiveCodeTest {

    @Test
    @DisplayName("오늘, 3일 이내(그제까지), 1주일 이내(6일 전까지), 그보다 오래되면 없다")
    void range() {
        LocalDate today = LocalDate.of(2027, 1, 10);
        assertThat(LastActiveCode.of(today, today)).isEqualTo(LastActiveCode.TODAY);
        assertThat(LastActiveCode.of(today.minusDays(1), today)).isEqualTo(LastActiveCode.WITHIN_3_DAYS);
        assertThat(LastActiveCode.of(today.minusDays(2), today)).isEqualTo(LastActiveCode.WITHIN_3_DAYS);
        assertThat(LastActiveCode.of(today.minusDays(3), today)).isEqualTo(LastActiveCode.WITHIN_WEEK);
        assertThat(LastActiveCode.of(today.minusDays(6), today)).isEqualTo(LastActiveCode.WITHIN_WEEK);
        assertThat(LastActiveCode.of(today.minusDays(7), today)).isNull();
        assertThat(LastActiveCode.of(null, today)).isNull();
    }
}
