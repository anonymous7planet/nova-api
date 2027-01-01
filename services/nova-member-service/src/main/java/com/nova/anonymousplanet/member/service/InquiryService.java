package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.inquiry.InquiryLimitException;
import com.nova.anonymousplanet.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.member.entity.InquiryEntity;
import com.nova.anonymousplanet.member.repository.InquiryRepository;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : InquiryService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의와 관리자 답변
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class InquiryService {

    /** 회원 한 명이 하루(한국 시간)에 할 수 있는 문의 수 */
    static final int DAILY_LIMIT = 5;
    /** 이 시간이 지나도록 답변하지 않으면 관리자 화면에 늦었다고 표시한다 */
    static final int OVERDUE_HOURS = 24;
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final MemberNameService memberNameService;
    private final InquiryRepository inquiryRepository;
    private final InquiryFileService inquiryFileService;
    private final UserProfileRepository userProfileRepository;
    private final AccountInternalClient accountClient;
    private final NotificationService notificationService;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;

    /** 문의하기. 가입 승인을 기다리는 회원도 할 수 있다 */
    @Transactional
    public InquiryDto.Summary create(Long userId, InquiryDto.CreateRequest request) {
        List<UserReportFileService.CheckedFile> files = inquiryFileService.check(request.files());
        userProfileRepository.findForUpdate(userId) // 동시에 보내도 하루 제한을 넘지 않도록 회원을 잠근다. 관리자 계정은 프로필이 없다
                .orElseThrow(() -> new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN));
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime today = LocalDate.now(clock.withZone(DAY_ZONE)).atStartOfDay(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
        if (inquiryRepository.countByUserIdAndInquiredAtGreaterThanEqual(userId, today) >= DAILY_LIMIT) {
            throw new InquiryLimitException();
        }
        InquiryEntity inquiry = inquiryRepository.save(InquiryEntity.create(userId, request.category(),
                encryptionProvider.encrypt(request.title()), encryptionProvider.encrypt(request.content()), now));
        inquiryFileService.save(inquiry.getId(), files);
        return toSummary(inquiry);
    }

    /** 내 문의 (최근 순) */
    @Transactional(readOnly = true)
    public NovaPagingResponse<InquiryDto.Summary> getMyInquiries(Long userId, int page, int size) {
        return NovaPagingUtils.from(inquiryRepository.findByUserIdOrderByIdDesc(userId, PageRequest.of(page, size)), this::toSummary);
    }

    /** 다른 회원의 문의이거나 없으면 404 */
    @Transactional(readOnly = true)
    public InquiryDto.Detail getMyInquiry(Long userId, Long inquiryId) {
        return toDetail(findMine(userId, inquiryId), false);
    }

    @Transactional(readOnly = true)
    public ReportDto.FileContent loadMyFile(Long userId, Long inquiryId, Long fileId) {
        findMine(userId, inquiryId);
        return inquiryFileService.load(inquiryId, fileId);
    }

    @Transactional(readOnly = true)
    public NovaPagingResponse<InquiryDto.AdminSummary> getInquiries(InquiryDto.SearchRequest request) {
        var rows = inquiryRepository.search(
                request.status() == null ? null : request.status() == InquiryStatusCode.ANSWERED,
                request.category(),
                request.from() == null ? null : request.from().atStartOfDay(),
                request.to() == null ? null : request.to().plusDays(1).atStartOfDay(), // 끝 날짜도 포함
                PageRequest.of(request.page(), request.size()));
        java.util.Map<String, String> names = memberNameService.masked(rows.getContent().stream().map(InquiryRepository.Row::userUuid).toList());
        return NovaPagingUtils.from(rows, row -> new InquiryDto.AdminSummary(toSummary(row.inquiry()), toMember(row, names), isOverdue(row.inquiry())));
    }

    @Transactional(readOnly = true)
    public InquiryDto.AdminDetail getInquiry(Long inquiryId) {
        InquiryRepository.Row row = inquiryRepository.findRow(inquiryId).orElseThrow(() -> notFound(inquiryId));
        return new InquiryDto.AdminDetail(toDetail(row.inquiry(), true), toMember(row, memberNameService.masked(java.util.Collections.singletonList(row.userUuid()))), isOverdue(row.inquiry()), loginId(row.inquiry().getAnsweredBy()));
    }

    /** 답변하고 회원의 알림함에 알린다. 한 번만 할 수 있고 고칠 수 없다. 탈퇴한 회원에게는 알리지 않는다 */
    @Transactional
    public InquiryDto.AdminDetail answer(UserInfo operator, Long inquiryId, String answer) {
        InquiryEntity inquiry = inquiryRepository.findForAnswer(inquiryId).orElseThrow(() -> notFound(inquiryId));
        if (inquiry.getStatus() == InquiryStatusCode.ANSWERED) {
            throw new ConflictException(MemberErrorCode.INQUIRY_ALREADY_ANSWERED);
        }
        inquiry.answer(encryptionProvider.encrypt(answer.trim()), operator.userId(), LocalDateTime.now(clock));
        inquiryRepository.flush(); // 아래 조회에 답변한 관리자가 보이게 한다
        InquiryDto.AdminDetail detail = getInquiry(inquiryId);
        if (detail.member().status() != UserStatusCode.WITHDRAWN) {
            notificationService.notify(inquiry.getUserId(), NotificationTypeCode.INQUIRY_ANSWERED, null, null, inquiryId);
        }
        return detail;
    }

    private InquiryEntity findMine(Long userId, Long inquiryId) {
        return inquiryRepository.findByIdAndUserId(inquiryId, userId).orElseThrow(() -> notFound(inquiryId));
    }

    private boolean isOverdue(InquiryEntity inquiry) {
        return inquiry.getStatus() == InquiryStatusCode.RECEIVED
                && !inquiry.getInquiredAt().isAfter(LocalDateTime.now(clock).minusHours(OVERDUE_HOURS));
    }

    private InquiryDto.Summary toSummary(InquiryEntity inquiry) {
        return new InquiryDto.Summary(inquiry.getId(), inquiry.getCategory(), encryptionProvider.decrypt(inquiry.getTitle()),
                inquiry.getStatus(), inquiry.getInquiredAt(), inquiry.getAnsweredAt());
    }

    private InquiryDto.Detail toDetail(InquiryEntity inquiry, boolean admin) {
        return new InquiryDto.Detail(toSummary(inquiry), encryptionProvider.decrypt(inquiry.getContent()),
                inquiryFileService.getFiles(inquiry.getId(), admin), encryptionProvider.decrypt(inquiry.getAnswer()));
    }

    private static InquiryDto.Member toMember(InquiryRepository.Row row, java.util.Map<String, String> names) {
        return new InquiryDto.Member(row.userUuid(), row.nickname(), names.get(row.userUuid()), row.userStatus());
    }

    private static RuntimeException notFound(Long inquiryId) {
        return new NotFoundException(MemberErrorCode.INQUIRY_NOT_FOUND).messageArgs(inquiryId);
    }

    /** 번호가 null 이거나 아이디가 없으면 null */
    private String loginId(Long userId) {
        return userId == null ? null : accountClient.getLoginIds(List.of(userId)).names().get(userId);
    }
}
