package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : DatingAgeServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 만 30세 안내와 31세 소개팅 종료
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class DatingAgeServiceTest {

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final ServiceModeService serviceModeService = mock(ServiceModeService.class);
    private final DatingAgeService service = new DatingAgeService(new ServiceModeProperties(24, 31), profiles, notifications, serviceModeService,
            Clock.fixed(Instant.parse("2026-12-26T00:00:00Z"), ZoneOffset.UTC));

    @Test
    @DisplayName("31세가 된 회원은 소개팅을 멈추고 알린 뒤 서비스 표시를 맞춘다")
    void endByAge() {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(1L);
        when(profiles.findDatingBornUntil(LocalDate.of(1995, 12, 26))).thenReturn(List.of(profile));

        service.endByAge();

        verify(profile).stopDating(any());
        verify(notifications).notify(1L, NotificationTypeCode.DATING_AGE_ENDED, null, null, null);
        verify(serviceModeService).moveByAge();
    }

    @Test
    @DisplayName("만 30세 소개팅 회원에게 종료 예정을 알린다")
    void noticeEnding() {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getId()).thenReturn(1L);
        when(profiles.findDatingBornBetween(LocalDate.of(1995, 12, 26), LocalDate.of(1996, 12, 26))).thenReturn(List.of(profile));

        service.noticeEnding();

        verify(notifications).notify(1L, NotificationTypeCode.DATING_ENDING_SOON, null, null, null);
    }
}
