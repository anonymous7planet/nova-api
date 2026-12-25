package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserReportMessageEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고할 때 함께 저장한 최근 대화. UserReportMessageRepository.copyRecent 가 채팅 대화를 복사해 만든다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_report_message",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_report_message", columnNames = {"report_id", "chat_message_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserReportMessageEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_message_id")
    private Long id;

    @Column(name = "report_id", nullable = false, updatable = false, comment = "신고 번호")
    private Long reportId;

    @Column(name = "chat_message_id", nullable = false, updatable = false, comment = "원래 대화 번호")
    private Long chatMessageId;

    @Column(name = "sender_user_id", nullable = false, updatable = false, comment = "보낸 회원 ID")
    private Long senderUserId;

    @Column(updatable = false, length = 5000, comment = "대화 내용 (암호화). 사진이면 NULL")
    private String content;

    @Column(name = "image_key", updatable = false, length = 100, comment = "사진 저장 위치. 글이면 NULL")
    private String imageKey;

    @Column(name = "sent_at", nullable = false, updatable = false, comment = "보낸 일시")
    private LocalDateTime sentAt;
}
