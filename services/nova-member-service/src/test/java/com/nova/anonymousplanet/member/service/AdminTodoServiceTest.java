package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.dto.v1.AdminTodoDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.member.repository.InquiryRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.UserReportRepository;
import com.nova.anonymousplanet.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminTodoServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 할 일 개수 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminTodoServiceTest {

    private final UserReportRepository reports = mock(UserReportRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final UserSanctionRepository sanctions = mock(UserSanctionRepository.class);
    private final InquiryRepository inquiries = mock(InquiryRepository.class);
    private final GuestInquiryRepository guestInquiries = mock(GuestInquiryRepository.class);
    private final com.nova.anonymousplanet.member.repository.MemberApplicationRepository applications =
            org.mockito.Mockito.mock(com.nova.anonymousplanet.member.repository.MemberApplicationRepository.class);
    private final AdminTodoService service = new AdminTodoService(reports, profiles, sanctions, inquiries, guestInquiries,
            applications, java.time.Clock.fixed(java.time.Instant.parse("2027-01-02T03:00:00Z"), java.time.ZoneId.of("UTC")));

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("신고 상태별 수, 승인 대기, 영구 정지 검토, 미답변 문의와 비회원 문의 수를 각 칸에 담고, 처리할 수 없는 일은 비운다")
    void getTodos() {
        when(reports.countByStatus(ReportStatusCode.RECEIVED)).thenReturn(3L);
        when(reports.countByStatus(ReportStatusCode.REVIEWED)).thenReturn(1L);
        when(profiles.count(any(Specification.class))).thenReturn(5L);
        when(sanctions.countByTypeAndCancelledAtIsNull(SanctionTypeCode.PERMANENT_REVIEW)).thenReturn(2L);
        when(inquiries.countByAnsweredAtIsNull()).thenReturn(4L);
        when(guestInquiries.countByAnsweredAtIsNull()).thenReturn(6L);
        assertThat(service.getTodos(as(UserRoleCode.SYSTEM))).usingRecursiveComparison().ignoringFields("applications").isEqualTo(new AdminTodoDto.TodoResponse(3, 1L, 5, 2L, 4, 6, null));
        assertThat(service.getTodos(as(UserRoleCode.ADMIN))).as("영구 정지는 최고관리자만").usingRecursiveComparison().ignoringFields("applications").isEqualTo(new AdminTodoDto.TodoResponse(3, 1L, 5, null, 4, 6, null));
        assertThat(service.getTodos(as(UserRoleCode.MANAGER))).as("2차 확인은 관리자 이상").usingRecursiveComparison().ignoringFields("applications").isEqualTo(new AdminTodoDto.TodoResponse(3, null, 5, null, 4, 6, null));
    }

    @Test
    @DisplayName("할 일이 없으면 모두 0")
    void empty() {
        assertThat(service.getTodos(as(UserRoleCode.SYSTEM))).usingRecursiveComparison().ignoringFields("applications").isEqualTo(new AdminTodoDto.TodoResponse(0, 0L, 0, 0L, 0, 0, null));
    }

    @Test
    @DisplayName("처리할 수 없는 일은 응답에 항목이 없다")
    void hiddenItems() {
        assertThat(com.nova.anonymousplanet.core.util.JsonUtils.toJson(service.getTodos(as(UserRoleCode.MANAGER))))
                .contains("receivedReports").doesNotContain("reviewedReports", "permanentReviews");
    }

    private static UserInfo as(UserRoleCode role) {
        return new UserInfo(1L, "admin", role, null, "127.0.0.1");
    }

    @Test
    @DisplayName("승인 단계별 할 일: 맞선은 관리자 이상, 오늘은 한국 시간 0시부터, 목표 시간은 맞선만 3일")
    void stageTodos() {
        org.mockito.Mockito.when(applications.countByStageAndStatusInAndDecidedAtGreaterThanEqual(
                org.mockito.ArgumentMatchers.eq(com.nova.anonymousplanet.member.constant.ApplicationStageCode.DATING), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(java.time.LocalDateTime.of(2027, 1, 1, 15, 0)))).thenReturn(7L);

        assertThat(service.getTodos(as(UserRoleCode.MANAGER)).applications()).hasSize(2)
                .anySatisfy(todo -> assertThat(todo.processedToday()).isEqualTo(7));
        assertThat(service.getTodos(as(UserRoleCode.ADMIN)).applications()).extracting(AdminTodoDto.StageTodo::targetHours).containsExactly(24, 24, 72);
    }
}
