package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminTodoDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.InquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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
    private final AdminTodoService service = new AdminTodoService(reports, profiles, sanctions, inquiries, guestInquiries);

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("신고 상태별 수, 승인 대기, 영구 정지 검토, 미답변 문의와 비회원 문의 수를 각 칸에 담는다")
    void getTodos() {
        when(reports.countByStatus(ReportStatusCode.RECEIVED)).thenReturn(3L);
        when(reports.countByStatus(ReportStatusCode.REVIEWED)).thenReturn(1L);
        when(profiles.count(any(Specification.class))).thenReturn(5L);
        when(sanctions.countByTypeAndCancelledAtIsNull(SanctionTypeCode.PERMANENT_REVIEW)).thenReturn(2L);
        when(inquiries.countByAnsweredAtIsNull()).thenReturn(4L);
        when(guestInquiries.countByAnsweredAtIsNull()).thenReturn(6L);
        assertThat(service.getTodos()).isEqualTo(new AdminTodoDto.TodoResponse(3, 1, 5, 2, 4, 6));
    }

    @Test
    @DisplayName("할 일이 없으면 모두 0")
    void empty() {
        assertThat(service.getTodos()).isEqualTo(new AdminTodoDto.TodoResponse(0, 0, 0, 0, 0, 0));
    }
}
