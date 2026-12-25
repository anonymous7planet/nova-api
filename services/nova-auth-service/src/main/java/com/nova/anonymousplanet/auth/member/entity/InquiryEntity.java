package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.constant.InquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : InquiryEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의. 제목·내용·답변은 암호화해 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_inquiry", indexes = {
        @Index(name = "idx_inquiry_user", columnList = "user_id, inquired_at"),
        @Index(name = "idx_inquiry_answered_at", columnList = "answered_at")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InquiryEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inquiry_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "문의한 회원 ID")
    private Long userId;

    @Column(name = "category_code", nullable = false, updatable = false, length = 20, comment = "문의 종류")
    private InquiryCategoryCode category;

    @Column(nullable = false, updatable = false, length = 512, comment = "제목 (암호화)")
    private String title;

    /** 2,000자를 암호화하면 최대 약 8,040자다 */
    @Column(nullable = false, updatable = false, columnDefinition = "TEXT", comment = "내용 (암호화)")
    private String content;

    @Column(name = "inquired_at", nullable = false, updatable = false, comment = "문의한 일시")
    private LocalDateTime inquiredAt;

    @Column(columnDefinition = "TEXT", comment = "답변 (암호화). 답변 전이면 NULL")
    private String answer;

    @Column(name = "answered_by", comment = "답변한 관리자 ID")
    private Long answeredBy;

    @Column(name = "answered_at", comment = "답변한 일시. 답변 전이면 NULL")
    private LocalDateTime answeredAt;

    /** 제목과 내용은 암호화한 값을 넣는다 */
    public static InquiryEntity create(Long userId, InquiryCategoryCode category, String encryptedTitle, String encryptedContent, LocalDateTime now) {
        InquiryEntity inquiry = new InquiryEntity();
        inquiry.userId = userId;
        inquiry.category = category;
        inquiry.title = encryptedTitle;
        inquiry.content = encryptedContent;
        inquiry.inquiredAt = now;
        return inquiry;
    }

    public InquiryStatusCode getStatus() {
        return answeredAt == null ? InquiryStatusCode.RECEIVED : InquiryStatusCode.ANSWERED;
    }

    /** 답변은 한 번만 하고 고칠 수 없다 */
    public void answer(String encryptedAnswer, Long operatorId, LocalDateTime now) {
        if (answeredAt != null) {
            throw new IllegalStateException("이미 답변한 문의입니다: " + id);
        }
        this.answer = encryptedAnswer;
        this.answeredBy = operatorId;
        this.answeredAt = now;
    }
}
