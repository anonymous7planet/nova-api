package com.nova.anonymousplanet.member.service;

import java.util.List;
import java.util.Arrays;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.Clock;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.member.dto.v1.AdminTodoDto;
import com.nova.anonymousplanet.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.member.repository.InquiryRepository;
import com.nova.anonymousplanet.member.repository.MemberSpecifications;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.UserReportRepository;
import com.nova.anonymousplanet.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminTodoService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자가 지금 처리할 일의 개수
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class AdminTodoService {

    /** 회원 목록에서 "승인 대기"로 찾은 것과 수가 같도록 같은 조건을 쓴다 */
    private static final AdminMemberDto.SearchQuery WAITING =
            AdminMemberDto.SearchQuery.builder().approval(SignupApprovalCode.WAITING).build();

    private final UserReportRepository userReportRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserSanctionRepository userSanctionRepository;
    private final InquiryRepository inquiryRepository;
    private final GuestInquiryRepository guestInquiryRepository;
    private final MemberApplicationRepository applicationRepository;
    private final Clock clock;

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final List<ApplicationStatusCode> WAITING_STATUSES = List.of(ApplicationStatusCode.WAITING, ApplicationStatusCode.ESCALATED);
    private static final List<ApplicationStatusCode> DECIDED_STATUSES = List.of(ApplicationStatusCode.APPROVED, ApplicationStatusCode.REJECTED);

    /** 권한이 모자라 처리할 수 없는 일은 세지 않고 null 로 둔다. 기준은 신고 확정(UserReportService)·영구 정지(UserSanctionService)와 같다 */
    @Transactional(readOnly = true)
    public AdminTodoDto.TodoResponse getTodos(UserInfo operator) {
        return new AdminTodoDto.TodoResponse(
                userReportRepository.countByStatus(ReportStatusCode.RECEIVED),
                operator.isAdminOrAbove() ? userReportRepository.countByStatus(ReportStatusCode.REVIEWED) : null,
                userProfileRepository.count(MemberSpecifications.matches(WAITING)),
                operator.isSuperAdmin() ? userSanctionRepository.countByTypeAndCancelledAtIsNull(SanctionTypeCode.PERMANENT_REVIEW) : null,
                inquiryRepository.countByAnsweredAtIsNull(),
                guestInquiryRepository.countByAnsweredAtIsNull(),
                applications(operator));
    }

    /** 목표 시간: 가입·소개팅 24시간, 맞선 3일 (ADM-R). 오늘은 한국 시간 0시부터다 */
    private List<AdminTodoDto.StageTodo> applications(UserInfo operator) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime today = LocalDate.now(clock.withZone(DAY_ZONE)).atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
        return Arrays.stream(ApplicationStageCode.values())
                .filter(stage -> stage != ApplicationStageCode.MATCH || operator.isAdminOrAbove())
                .map(stage -> {
                    int targetHours = stage == ApplicationStageCode.MATCH ? 72 : 24;
                    return new AdminTodoDto.StageTodo(stage,
                            applicationRepository.countByStageAndStatusIn(stage, WAITING_STATUSES),
                            applicationRepository.countByStageAndStatusInAndCreatedAtBefore(stage, WAITING_STATUSES, now.minusHours(targetHours)),
                            targetHours,
                            applicationRepository.countByStageAndStatusInAndDecidedAtGreaterThanEqual(stage, DECIDED_STATUSES, today));
                })
                .toList();
    }
}
