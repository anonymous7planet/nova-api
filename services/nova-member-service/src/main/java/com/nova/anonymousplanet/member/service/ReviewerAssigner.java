package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ReviewerAssigner
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 심사 담당자를 정한다. 매니저·관리자(맞선이 생기면 관리자) 가운데 랜덤이고 최고관리자는 뽑지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewerAssigner {

    private final AccountInternalClient accountClient;
    private final MemberApplicationRepository applicationRepository;
    private final Clock clock;

    /** 사용 중인 심사자 (최고관리자 포함) */
    public List<AccountInternalDto.Reviewer> reviewers() {
        return accountClient.getReviewers().reviewers();
    }

    /** 새 신청의 담당자. 뽑을 사람이 없거나 auth 를 부르지 못하면 비워 두고 {@link #reassign()} 이 다시 정한다 */
    void assignNew(MemberApplicationEntity application) {
        try {
            application.assign(pick(reviewers(), application.getStage()), LocalDateTime.now(clock));
        } catch (RuntimeException e) {
            log.warn("담당자를 정하지 못함 userId={}", application.getUserId(), e);
        }
    }

    /** 담당자가 없거나 사용 중지·삭제·등급 변경으로 심사할 수 없게 된 처리 전 신청을 다시 랜덤 배정한다 */
    @Scheduled(fixedDelayString = "${nova.member.reassign-delay-ms:300000}", initialDelayString = "${nova.member.reassign-delay-ms:300000}")
    @Transactional
    public void reassign() {
        List<MemberApplicationEntity> open = applicationRepository.findByStatusIn(List.of(ApplicationStatusCode.WAITING, ApplicationStatusCode.ESCALATED));
        if (open.isEmpty()) {
            return;
        }
        List<AccountInternalDto.Reviewer> reviewers = reviewers();
        Set<Long> active = reviewers.stream().map(AccountInternalDto.Reviewer::userId).collect(Collectors.toSet());
        for (MemberApplicationEntity application : open) {
            if (application.getAssigneeId() == null || !active.contains(application.getAssigneeId())) {
                Long next = pick(reviewers, application.getStage());
                if (next != null || application.getAssigneeId() != null) {
                    application.assign(next, LocalDateTime.now(clock));
                    log.info("담당자 재배정 userId={}, assigneeId={}", application.getUserId(), next);
                }
            }
        }
    }

    /** 맞선은 관리자만 심사한다 */
    private static Long pick(List<AccountInternalDto.Reviewer> reviewers, ApplicationStageCode stage) {
        List<Long> pool = reviewers.stream().filter(r -> stage == ApplicationStageCode.MATCH ? r.role() == UserRoleCode.ADMIN : r.role() != UserRoleCode.SYSTEM).map(AccountInternalDto.Reviewer::userId).toList();
        return pool.isEmpty() ? null : pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
    }
}
