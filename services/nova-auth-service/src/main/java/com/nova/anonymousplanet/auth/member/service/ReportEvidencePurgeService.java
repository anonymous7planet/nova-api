package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.configuration.properties.ReportEvidenceProperties;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.repository.ReportEvidenceRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ReportEvidencePurgeService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 보관 기간이 지난 신고의 내용, 증거 파일, 복사한 대화를 지운다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(ReportEvidenceProperties.class)
public class ReportEvidencePurgeService {

    private static final Set<SanctionTypeCode> PERMANENT_TYPES = Set.of(SanctionTypeCode.PERMANENT, SanctionTypeCode.PERMANENT_REVIEW);

    private final ReportEvidenceRepository reportEvidenceRepository;
    private final UserReportRepository userReportRepository;
    private final FileStorage fileStorage;
    private final EntityManager entityManager;
    private final ReportEvidenceProperties properties;
    private final Clock clock;

    /** 처리할 신고 번호. 앞에서 처리한 번호(afterId) 다음부터 준다. 기간을 정하지 않았으면 없다 */
    @Transactional(readOnly = true)
    public List<Long> findTargets(Long afterId, int size) {
        if (properties.purgeAfter() == null) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return reportEvidenceRepository.findTargets(afterId, now.minus(properties.purgeAfter()), now.minusYears(SanctionPolicy.POINT_YEARS),
                ReportStatusCode.REJECTED, ReportStatusCode.ACCEPTED, PERMANENT_TYPES, Limit.of(size));
    }

    /** 신고 하나를 처리한다. 하나라도 실패하면 모두 취소되어 다음 날 다시 한다. 되돌릴 수 없다 */
    @Transactional
    public void purge(Long reportId) {
        LocalDateTime now = LocalDateTime.now(clock);
        UserReportEntity report = userReportRepository.findForHandling(reportId).orElseThrow();
        if (properties.purgeAfter() == null || !reportEvidenceRepository.isExpired(reportId, now.minus(properties.purgeAfter()),
                now.minusYears(SanctionPolicy.POINT_YEARS), ReportStatusCode.REJECTED, ReportStatusCode.ACCEPTED, PERMANENT_TYPES)) {
            throw new IllegalStateException("증거를 지울 수 있는 신고가 아닙니다: " + reportId);
        }
        List<String> files = new ArrayList<>(reportEvidenceRepository.findFileKeys(reportId));
        files.addAll(reportEvidenceRepository.findUnsharedImageKeys(reportId)); // 대화를 지우면 어느 사진인지 찾을 수 없다
        reportEvidenceRepository.deleteFiles(reportId);
        reportEvidenceRepository.deleteMessages(reportId);
        report.purgeEvidence(now);
        entityManager.flush();
        // 파일은 되돌릴 수 없으므로 DB 가 모두 성공한 뒤 마지막에 지운다. 이미 없는 파일은 그냥 넘어간다
        files.forEach(fileStorage::delete);
        log.info("신고 증거 삭제 reportId={}, files={}", reportId, files.size());
    }
}
