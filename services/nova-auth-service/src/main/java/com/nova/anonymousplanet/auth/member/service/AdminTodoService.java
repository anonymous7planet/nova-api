package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.dto.v1.AdminTodoDto;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.InquiryRepository;
import com.nova.anonymousplanet.auth.member.repository.MemberSpecifications;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.member.repository.UserSanctionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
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

    @Transactional(readOnly = true)
    public AdminTodoDto.TodoResponse getTodos() {
        return new AdminTodoDto.TodoResponse(
                userReportRepository.countByStatus(ReportStatusCode.RECEIVED),
                userReportRepository.countByStatus(ReportStatusCode.REVIEWED),
                userProfileRepository.count(MemberSpecifications.matches(WAITING)),
                userSanctionRepository.countByTypeAndCancelledAtIsNull(SanctionTypeCode.PERMANENT_REVIEW),
                inquiryRepository.countByAnsweredAtIsNull(),
                guestInquiryRepository.countByAnsweredAtIsNull());
    }
}
