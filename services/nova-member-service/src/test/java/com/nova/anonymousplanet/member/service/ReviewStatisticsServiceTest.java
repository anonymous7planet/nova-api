package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.repository.ReviewStatisticsRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ReviewStatisticsServiceTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 심사 통계의 비율·시간과 5명 미만 가림
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class ReviewStatisticsServiceTest {

    private final ReviewStatisticsRepository repository = mock(ReviewStatisticsRepository.class);
    private final ReviewStatisticsService service = new ReviewStatisticsService(repository, mock(MemberApplicationRepository.class), Clock.systemUTC());

    private static List<ReviewStatisticsRepository.Decision> decisions(ApplicationStatusCode status, int count) {
        LocalDateTime applied = LocalDateTime.of(2027, 1, 1, 0, 0);
        List<ReviewStatisticsRepository.Decision> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new ReviewStatisticsRepository.Decision(ApplicationStageCode.SIGNUP, status, null, applied, applied.plusHours(2)));
        }
        return list;
    }

    @Test
    @DisplayName("승인율과 평균 처리 시간을 주고, 한쪽이 5명 미만이면 비율도 가린다")
    void stageStatistics() {
        List<ReviewStatisticsRepository.Decision> enough = decisions(ApplicationStatusCode.APPROVED, 15);
        enough.addAll(decisions(ApplicationStatusCode.REJECTED, 5));
        when(repository.findDecisions(any(), any())).thenReturn(enough);
        assertThat(service.getReviews(30).getFirst()).satisfies(signup -> {
            assertThat(signup.approvalRate()).isEqualTo(75.0);
            assertThat(signup.averageHours()).isEqualTo(2.0);
        });

        when(repository.findDecisions(any(), any())).thenReturn(decisions(ApplicationStatusCode.APPROVED, 6));
        assertThat(service.getReviews(30).getFirst()).satisfies(signup -> {
            assertThat(signup.approved()).isEqualTo(6);
            assertThat(signup.rejected()).isNull();
            assertThat(signup.approvalRate()).isNull();
        });
        assertThat(service.getFriend().activeMembers()).isNull();
    }
}
