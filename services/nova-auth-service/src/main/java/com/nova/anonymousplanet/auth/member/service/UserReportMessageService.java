package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.repository.UserReportMessageRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserReportMessageService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고 증거로 저장한 대화. 관리자는 신고된 대화만 볼 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class UserReportMessageService {

    private final UserReportMessageRepository messageRepository;
    private final UserReportRepository userReportRepository;
    private final EncryptionProvider encryptionProvider;
    private final FileStorage fileStorage;

    /** 두 회원의 최근 대화 50개까지. 대화한 적이 없으면 아무것도 저장하지 않는다 */
    @Transactional
    public void saveRecent(Long reportId, Long reporterUserId, Long reportedUserId) {
        messageRepository.copyRecent(reportId, Math.min(reporterUserId, reportedUserId), Math.max(reporterUserId, reportedUserId));
    }

    @Transactional(readOnly = true)
    public long count(Long reportId) {
        return messageRepository.countByReportId(reportId);
    }

    @Transactional(readOnly = true)
    public List<ReportDto.ChatMessage> getMessages(Long reportId) {
        UserReportEntity report = userReportRepository.findById(reportId)
                .orElseThrow(() -> new NotFoundException(AuthErrorCode.REPORT_NOT_FOUND).messageArgs(reportId));
        return messageRepository.findByReportIdOrderByChatMessageIdAsc(reportId).stream()
                .map(m -> new ReportDto.ChatMessage(m.getChatMessageId(), m.getSenderUserId().equals(report.getReportedUserId()),
                        encryptionProvider.decrypt(m.getContent()),
                        m.getImageKey() == null ? null : "/api/auth/v1/admin/reports/" + reportId + "/messages/" + m.getChatMessageId() + "/image",
                        m.getSentAt()))
                .toList();
    }

    /** 대화의 사진 (JPEG). 이 신고의 대화가 아니거나 사진이 아니면 404 */
    @Transactional(readOnly = true)
    public byte[] loadImage(Long reportId, Long messageId) {
        return messageRepository.findByReportIdAndChatMessageId(reportId, messageId)
                .filter(m -> m.getImageKey() != null)
                .flatMap(m -> fileStorage.load(m.getImageKey()))
                .orElseThrow(() -> new NotFoundException(AuthErrorCode.CHAT_IMAGE_NOT_FOUND).messageArgs(messageId));
    }
}
