package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : InactivityServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 미접속 안내와 휴면
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class InactivityServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 2, 10, 10, 0);

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final TransactionTemplate transaction = mock(TransactionTemplate.class);

    private UserProfileEntity run(UserProfileEntity profile) {
        doAnswer(call -> {
            call.<Consumer<Object>>getArgument(0).accept(null);
            return null;
        }).when(transaction).executeWithoutResult(any());
        when(profiles.findInactive(NOW.minusDays(5))).thenReturn(List.of(1L));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(profile));
        new InactivityService(profiles, notifications, transaction, Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC)).run();
        return profile;
    }

    private static UserProfileEntity away(int days) {
        UserProfileEntity profile = org.springframework.beans.BeanUtils.instantiateClass(UserProfileEntity.class);
        ReflectionTestUtils.setField(profile, "id", 1L);
        ReflectionTestUtils.setField(profile, "lastAccessAt", NOW.minusDays(days));
        return profile;
    }

    @Test
    @DisplayName("30일이 지나도 23일 안내를 먼저 보내고, 안내한 지 7일 뒤에 휴면이 된다")
    void warnBeforeDormant() {
        UserProfileEntity profile = run(away(40));
        assertThat(profile.getDormantAt()).isNull();
        verify(notifications).notify(1L, NotificationTypeCode.INACTIVITY, null, null, 23L);

        run(profile);
        assertThat(profile.getDormantAt()).as("안내한 날에는 끝내지 않는다").isNull();

        ReflectionTestUtils.setField(profile, "inactiveWarnedAt", NOW.minusDays(7));
        run(profile);
        assertThat(profile.getDormantAt()).isEqualTo(NOW);
        verify(notifications).notify(1L, NotificationTypeCode.INACTIVITY, null, null, 30L);
    }

    @Test
    @DisplayName("일반회원에게는 5·7일 안내를 보내지 않는다")
    void generalMember() {
        run(away(8));

        verifyNoInteractions(notifications);
    }
}
