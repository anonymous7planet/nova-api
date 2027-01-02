package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ReportSourceCode;
import java.util.stream.Stream;
import java.util.Objects;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import java.util.Map;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.member.entity.UserReportEntity;
import com.nova.anonymousplanet.member.repository.UserReportRepository;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : UserReportService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 접수와 처리. 처리는 결과만 남기고 회원을 정지하지 않는다 (정지는 UserSuspensionService, 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class UserReportService {

    private final MemberNameService memberNameService;
    private final UserReportRepository userReportRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccountInternalClient accountClient;
    private final UserReportFileService userReportFileService;
    private final UserReportMessageService userReportMessageService;
    private final UserSanctionService userSanctionService;
    private final FriendService friendService;
    private final Clock clock;

    /** 신고 접수. 증거 파일이 1개 이상 있어야 하고, 두 사람의 최근 대화도 함께 저장한다. 신고당한 회원에게는 알리지 않는다 */
    @Transactional
    public void report(Long reporterUserId, ReportDto.CreateRequest request, List<MultipartFile> files) {
        if (!userProfileRepository.existsById(reporterUserId)) {
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN); // 관리자 계정은 신고할 수 없다
        }
        UserProfileEntity reported = userProfileRepository.findByUserUuid(request.reportedUserUuid())
                .filter(member -> member.getAccountStatus() != UserStatusCode.WITHDRAWN && member.getAccountStatus() != UserStatusCode.PENDING) // 승인 전 회원은 아무에게도 보이지 않는다
                .orElseThrow(UserNotFoundException::new);
        if (reported.getId().equals(reporterUserId)) {
            throw new BadRequestException(MemberErrorCode.SELF_REPORT);
        }
        if (request.reasonCode() == ReportReasonCode.OTHER && request.description() == null) {
            throw new BadRequestException(MemberErrorCode.REPORT_DESCRIPTION_REQUIRED);
        }
        List<UserReportFileService.CheckedFile> checkedFiles = userReportFileService.check(files);
        if (userReportRepository.existsByOpenKey(UserReportEntity.openKey(reporterUserId, reported.getId()))) {
            throw new ConflictException(MemberErrorCode.REPORT_ALREADY_RECEIVED);
        }
        UserReportEntity report = UserReportEntity.create(reporterUserId, reported.getId(), request.reasonCode(), request.description());
        ReportSourceCode source = friendService.sourceBetween(reporterUserId, reported.getId()); // 갈라놓기 전에 확인한다
        if (source != null) {
            report.changeSource(source);
        }
        try {
            report = userReportRepository.saveAndFlush(report);
        } catch (DataIntegrityViolationException e) { // 확인과 저장 사이에 같은 신고가 먼저 저장된 경우
            throw new ConflictException(MemberErrorCode.REPORT_ALREADY_RECEIVED);
        }
        userReportFileService.save(report.getId(), checkedFiles);
        friendService.separate(reporterUserId, reported.getId());
        // 채팅방을 잠그고 닫은 뒤에 복사해야 방금 보낸 대화까지 들어간다
        userReportMessageService.saveRecent(report.getId(), reporterUserId, reported.getId());
        userProfileRepository.copyReport(reported.getId()); // 신고 횟수 사본은 직접 올린다
        accountClient.increaseReportCount(reported.getId()); // 계정 변경은 마지막에
    }

    @Transactional(readOnly = true)
    public NovaPagingResponse<ReportDto.ReportSummary> getReports(ReportDto.SearchQuery query, int page, int size) {
        MemberKeyword keyword = MemberKeyword.of(accountClient, query.nickname(), query.name());
        var rows = userReportRepository.search(query.status(), query.reasonCode(), query.reportedUserUuid(), query.source(),
                keyword.nickname(), keyword.byName(), keyword.userIds(), PageRequest.of(page, size));
        Map<String, String> names = memberNameService.masked(rows.getContent().stream()
                .flatMap(row -> Stream.of(row.reportedUuid(), row.reporterUuid())).toList());
        return NovaPagingUtils.from(rows, row -> row.toSummary(names));
    }

    @Transactional(readOnly = true)
    public ReportDto.ReportDetail getReport(Long reportId) {
        UserReportRepository.Row row = userReportRepository.findRow(reportId).orElseThrow(() -> notFound(reportId));
        Map<Long, String> loginIds = accountClient.getLoginIds(Stream.of(row.handledBy(), row.confirmedBy()).filter(Objects::nonNull).distinct().toList()).names();
        return row.toDetail(row.handledBy() == null ? null : loginIds.get(row.handledBy()), row.confirmedBy() == null ? null : loginIds.get(row.confirmedBy()),
                userReportFileService.getFiles(reportId), userReportMessageService.count(reportId), userSanctionService.currentPoints(row.reportedUserId()),
                userSanctionService.findByReport(reportId),
                memberNameService.masked(Stream.of(row.reportedUuid(), row.reporterUuid()).filter(Objects::nonNull).toList()));
    }

    /** 1차 검토 (매니저 이상). 기각하면 끝나고, 위반이면 다른 관리자의 2차 확인을 기다린다 */
    @Transactional
    public ReportDto.ReportDetail handle(UserInfo operator, Long reportId, ReportDto.HandleRequest request) {
        UserReportEntity report = userReportRepository.findForHandling(reportId).orElseThrow(() -> notFound(reportId));
        if (report.getStatus() != ReportStatusCode.RECEIVED) {
            throw new ConflictException(MemberErrorCode.REPORT_ALREADY_HANDLED);
        }
        String before = report.getStatus().getDesc();
        LocalDateTime now = LocalDateTime.now(clock);
        String memo = request.memo().trim();
        if (request.source() != null && request.source() != report.getSource()) {
            AdminActivityContext.change("신고 출처", report.getSource().getDesc(), request.source().getDesc());
            report.changeSource(request.source());
        }
        if (request.accepted()) {
            report.review(request.violationCode(), points(report, request), request.sameIncidentReportId(), memo, operator.userId(), now);
        } else {
            report.reject(memo, operator.userId(), now);
        }
        return changed(report, before);
    }

    /** 위반 점수를 정한다. 같은 사건으로 묶으면 0점 */
    private int points(UserReportEntity report, ReportDto.HandleRequest request) {
        if (request.violationCode() == null) {
            throw new BadRequestException(MemberErrorCode.REPORT_VIOLATION_REQUIRED);
        }
        if (request.sameIncidentReportId() != null) {
            userReportRepository.findById(request.sameIncidentReportId())
                    .filter(other -> other.getStatus() == ReportStatusCode.ACCEPTED && other.getSameIncidentReportId() == null
                            && other.getReportedUserId().equals(report.getReportedUserId()))
                    .orElseThrow(() -> new BadRequestException(MemberErrorCode.SAME_INCIDENT_INVALID));
            return 0;
        }
        if (request.violationCode() != ReportReasonCode.OTHER) {
            return request.violationCode().getPoints();
        }
        if (request.points() == null) {
            throw new BadRequestException(MemberErrorCode.REPORT_POINTS_REQUIRED);
        }
        return request.points();
    }

    /** 2차 확인 (관리자 이상, 1차 검토한 사람은 안 됨). 확정하면 점수에 따라 바로 제재한다 */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 회원을 잠근 뒤에 점수를 셀 때 방금 끝난 다른 확정까지 보이게 한다
    public ReportDto.ReportDetail confirm(UserInfo operator, Long reportId, ReportDto.ConfirmRequest request) {
        AdminPermissions.requireAdmin(operator);
        UserReportEntity report = userReportRepository.findForHandling(reportId).orElseThrow(() -> notFound(reportId));
        if (report.getStatus() != ReportStatusCode.REVIEWED) {
            throw new ConflictException(report.isClosed() ? MemberErrorCode.REPORT_ALREADY_HANDLED : MemberErrorCode.REPORT_NOT_REVIEWED);
        }
        if (operator.userId().equals(report.getHandledBy())) {
            throw new ForbiddenException(MemberErrorCode.REPORT_SAME_REVIEWER);
        }
        String before = report.getStatus().getDesc();
        report.confirm(request.approved(), request.memo().trim(), operator.userId(), LocalDateTime.now(clock));
        boolean serious = request.approved() && Boolean.TRUE.equals(request.serious());
        // 심각한 위반은 같은 사건으로 묶었어도 바로 정지한다
        if (request.approved() && (serious || report.getSameIncidentReportId() == null)) {
            userSanctionService.apply(report, serious);
        }
        return changed(report, before);
    }

    private ReportDto.ReportDetail changed(UserReportEntity report, String before) {
        AdminActivityContext.change("상태", before, report.getStatus().getDesc());
        userReportRepository.flush(); // 아래 조회에 바꾼 내용이 보이게 한다
        return getReport(report.getId());
    }

    private static RuntimeException notFound(Long reportId) {
        return new NotFoundException(MemberErrorCode.REPORT_NOT_FOUND).messageArgs(reportId);
    }
}
