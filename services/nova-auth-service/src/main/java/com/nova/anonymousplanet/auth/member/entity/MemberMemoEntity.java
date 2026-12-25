package com.nova.anonymousplanet.auth.member.entity;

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
 * fileName : MemberMemoEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 운영 메모. 관리자끼리만 보고, 회원용 API 에는 절대 내보내지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_member_memo", indexes = @Index(name = "idx_member_memo_user", columnList = "user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberMemoEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "memo_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "메모 대상 회원 ID")
    private Long userId;

    /** 이름이나 연락처를 적을 수 있어 암호화한다. 500자를 암호화하면 최대 약 2,040자다 */
    @Column(nullable = false, updatable = false, columnDefinition = "TEXT", comment = "내용 (암호화)")
    private String content;

    @Column(name = "written_by", nullable = false, updatable = false, comment = "쓴 관리자 ID")
    private Long writtenBy;

    @Column(name = "written_at", nullable = false, updatable = false, comment = "쓴 일시")
    private LocalDateTime writtenAt;

    /** 내용은 암호화한 값을 넣는다 */
    public static MemberMemoEntity create(Long userId, String encryptedContent, Long operatorId, LocalDateTime now) {
        MemberMemoEntity memo = new MemberMemoEntity();
        memo.userId = userId;
        memo.content = encryptedContent;
        memo.writtenBy = operatorId;
        memo.writtenAt = now;
        return memo;
    }
}
