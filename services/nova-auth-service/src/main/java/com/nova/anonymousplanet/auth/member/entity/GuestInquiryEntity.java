package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.constant.GuestInquiryCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : GuestInquiryEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 1:1 문의. 이름·이메일·제목·내용·답변은 암호화하고 조회 비밀번호는 해시로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_guest_inquiry",
        uniqueConstraints = @UniqueConstraint(name = "uk_guest_inquiry_no", columnNames = "inquiry_no"),
        indexes = @Index(name = "idx_guest_inquiry_answered_at", columnList = "answered_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuestInquiryEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inquiry_id")
    private Long id;

    @Column(name = "inquiry_no", nullable = false, updatable = false, length = 20, comment = "접수 번호. 답변을 확인할 때 쓴다")
    private String inquiryNo;

    @Column(name = "category_code", nullable = false, updatable = false, length = 20, comment = "분류 (SERVICE, SIGNUP, PARTNERSHIP, OTHER)")
    private GuestInquiryCategoryCode category;

    @Column(nullable = false, updatable = false, length = 512, comment = "이름 (암호화)")
    private String name;

    @Column(nullable = false, updatable = false, length = 512, comment = "이메일 (암호화)")
    private String email;

    @Column(nullable = false, updatable = false, length = 512, comment = "제목 (암호화)")
    private String title;

    @Column(nullable = false, updatable = false, columnDefinition = "TEXT", comment = "내용 (암호화)")
    private String content;

    @Column(nullable = false, updatable = false, length = 100, comment = "조회 비밀번호 (해시)")
    private String password;

    @Column(name = "privacy_agreed_at", nullable = false, updatable = false, comment = "개인정보 수집에 동의한 일시")
    private LocalDateTime privacyAgreedAt;

    @Column(name = "inquired_at", nullable = false, updatable = false, comment = "문의한 일시")
    private LocalDateTime inquiredAt;

    @Column(columnDefinition = "TEXT", comment = "답변 (암호화). 답변 전이면 NULL")
    private String answer;

    @Column(name = "answered_by", comment = "답변한 관리자 ID")
    private Long answeredBy;

    @Column(name = "answered_at", comment = "답변한 일시. 답변 전이면 NULL")
    private LocalDateTime answeredAt;

    /** name·email·title·content 는 암호화한 값, password 는 해시를 넣는다. 동의해야 문의할 수 있으므로 동의 일시는 문의 일시와 같다 */
    @Builder
    private GuestInquiryEntity(String inquiryNo, GuestInquiryCategoryCode category, String name, String email, String title,
                               String content, String password, LocalDateTime inquiredAt) {
        this.inquiryNo = inquiryNo;
        this.category = category;
        this.name = name;
        this.email = email;
        this.title = title;
        this.content = content;
        this.password = password;
        this.privacyAgreedAt = inquiredAt;
        this.inquiredAt = inquiredAt;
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
