package com.nova.anonymousplanet.auth.service;

import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserSuspensionServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 일반 회원 이용 정지·해제 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class UserSuspensionServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 9, 0);

    private final UserRepository userRepository = mock(UserRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final UserSuspensionService service = new UserSuspensionService(org.mockito.Mockito.mock(UserStatusHistoryService.class), userRepository, eventPublisher,
            Clock.fixed(Instant.parse("2026-12-24T09:00:00Z"), ZoneOffset.UTC));
    private UserEntity member;

    @BeforeEach
    void setUp() {
        member = UserEntity.createUser("member", "e", "p", null, "encoded", LoginProviderCode.LOCAL, UserRoleCode.USER,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        member.approveRegistration();
    }

    @Test
    @DisplayName("기간이 끝난 정지를 풀 때마다 알린다")
    void releaseExpired() {
        member.suspendUntil("욕설", NOW.minusDays(8), NOW);
        when(userRepository.findExpiredSuspensions(UserStatusCode.SUSPENDED, NOW)).thenReturn(List.of(member));

        service.releaseExpired();

        assertThat(member.getStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(member.getSuspendedUntil()).isNull();
        verify(eventPublisher).publishEvent(new AccountEvent.StatusChanged(null, UserStatusCode.NORMAL, null));
    }
}
