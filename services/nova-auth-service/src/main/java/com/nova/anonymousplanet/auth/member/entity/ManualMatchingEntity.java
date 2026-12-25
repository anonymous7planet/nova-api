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
 * fileName : ManualMatchingEntity
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 관리자가 두 회원을 서로에게 소개한 기록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_manual_matching", indexes = {
        @Index(name = "idx_manual_matching_user1", columnList = "user1_id"),
        @Index(name = "idx_manual_matching_user2", columnList = "user2_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ManualMatchingEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "manual_matching_id")
    private Long id;

    @Column(name = "user1_id", nullable = false, updatable = false, comment = "관리자가 먼저 고른 회원 ID")
    private Long user1Id;

    @Column(name = "user2_id", nullable = false, updatable = false, comment = "후보에서 고른 회원 ID")
    private Long user2Id;

    @Column(name = "total_score", nullable = false, updatable = false, comment = "이어 줄 때의 소개 점수 (0~100)")
    private Integer totalScore;

    /** 이름이나 연락처를 적을 수 있어 암호화한다 */
    @Column(name = "reason", columnDefinition = "TEXT", comment = "고른 이유 (암호화). 둘 중 한 명의 개인정보를 지우면 함께 지움")
    private String reason;

    @Column(name = "matched_by", nullable = false, updatable = false, comment = "이어 준 관리자 ID")
    private Long matchedBy;

    @Column(name = "matched_at", nullable = false, updatable = false, comment = "이어 준 일시")
    private LocalDateTime matchedAt;

    /** 이유는 암호화한 값을 넣는다 */
    public static ManualMatchingEntity create(Long user1Id, Long user2Id, int totalScore, String encryptedReason, Long operatorId, LocalDateTime now) {
        ManualMatchingEntity matching = new ManualMatchingEntity();
        matching.user1Id = user1Id;
        matching.user2Id = user2Id;
        matching.totalScore = totalScore;
        matching.reason = encryptedReason;
        matching.matchedBy = operatorId;
        matching.matchedAt = now;
        return matching;
    }
}
