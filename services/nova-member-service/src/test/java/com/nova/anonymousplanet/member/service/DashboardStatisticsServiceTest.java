package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.member.repository.DashboardStatisticsRepository;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : DashboardStatisticsServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 대시보드 통계의 계산과 분석가 가림
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class DashboardStatisticsServiceTest {

    private final DashboardStatisticsRepository repository = mock(DashboardStatisticsRepository.class);
    private final DashboardStatisticsService service =
            new DashboardStatisticsService(repository, mock(MemberApplicationRepository.class), Clock.systemUTC());

    @Test
    @DisplayName("정상은 전체에서 정지·휴면·휴면 예정을 뺀 수이고, 분석가에게는 5 미만을 주지 않는다")
    void memberTypes() {
        when(repository.countType(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new DashboardStatisticsRepository.TypeCount(20L, 5L, 2L, 3L, 1L, 0L, 6L));

        assertThat(service.getMemberTypes(UserRoleCode.MANAGER).get(1)).satisfies(date -> {
            assertThat(date.normal()).isEqualTo(10);
            assertThat(date.dormant()).isEqualTo(2);
        });
        assertThat(service.getMemberTypes(UserRoleCode.ANALYST).get(1)).satisfies(date -> {
            assertThat(date.normal()).isEqualTo(10);
            assertThat(date.suspended()).isEqualTo(5);
            assertThat(date.dormant()).isNull();
            assertThat(date.todayStarted()).isNull();
        });
        assertThat(service.getApprovals(UserRoleCode.ANALYST)).hasSize(3).allSatisfy(a -> assertThat(a.waiting()).isNull());
    }
}
