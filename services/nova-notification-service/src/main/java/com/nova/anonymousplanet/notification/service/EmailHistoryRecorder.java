package com.nova.anonymousplanet.notification.service;

import com.nova.anonymousplanet.notification.domain.entity.EmailHistoryEntity;
import com.nova.anonymousplanet.notification.repository.EmailHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.service
 * fileName : EmailHistoryRecorder
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 메일 발송 이력을 항상 별도 트랜잭션으로 바로 저장한다.
 * 발송이 실패하면 예외를 다시 던져 Kafka가 재시도하게 하는데, 같은 트랜잭션에 기록하면 그때 실패 이력까지 취소된다.
 * 재시도할 때마다 이력이 한 줄씩 남는다 (한 줄 = 발송 시도 한 번).
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.REQUIRES_NEW)
public class EmailHistoryRecorder {

    private final EmailHistoryRepository emailHistoryRepository;

    /** 발송 전 상태(PENDING)로 저장한다 */
    public EmailHistoryEntity pending(EmailHistoryEntity history) {
        return emailHistoryRepository.save(history);
    }

    public void success(Long historyId) {
        find(historyId).success();
    }

    public void failed(Long historyId, String reason, boolean permanent) {
        find(historyId).failed(reason, permanent);
    }

    private EmailHistoryEntity find(Long historyId) {
        return emailHistoryRepository.findById(historyId)
                .orElseThrow(() -> new IllegalStateException("메일 발송 이력을 찾을 수 없습니다. id=" + historyId));
    }
}
