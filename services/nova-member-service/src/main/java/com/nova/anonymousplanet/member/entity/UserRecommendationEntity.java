package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.service.MatchScore;
import com.nova.anonymousplanet.core.constant.YesNoCode;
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
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : UserRecommendationEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원에게 소개한 상대. 항목별 점수와 본 시각은 나중에 추천을 학습시킬 때 쓰는 기록이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_recommendation",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_recommendation_user_target", columnNames = {"user_id", "target_user_id"}),
        indexes = {
                @Index(name = "idx_user_recommendation_user_date", columnList = "user_id, recommended_on"),
                @Index(name = "idx_user_recommendation_date_target", columnList = "recommended_on, target_user_id"),
                @Index(name = "idx_user_recommendation_manual", columnList = "manual_matching_id")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserRecommendationEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recommendation_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false, comment = "소개를 받은 회원 ID")
    private Long userId;

    @Column(name = "target_user_id", nullable = false, updatable = false, comment = "소개된 회원 ID")
    private Long targetUserId;

    @Column(name = "recommended_on", nullable = false, updatable = false, comment = "소개한 날 (한국 날짜)")
    private LocalDate recommendedOn;

    @Column(name = "sort_order", nullable = false, updatable = false, comment = "노출 순서 (1부터)")
    private Integer sortOrder;

    @Column(name = "total_score", nullable = false, updatable = false, comment = "총점 (0~100)")
    private Integer totalScore;

    @Column(name = "hobby_score", nullable = false, updatable = false, comment = "관심사 점수 (0~관심사 비율)")
    private Integer hobbyScore;

    @Column(name = "age_score", nullable = false, updatable = false, comment = "나이 점수 (0~나이 비율)")
    private Integer ageScore;

    @Column(name = "region_score", nullable = false, updatable = false, comment = "사는 곳 점수 (0~사는 곳 비율)")
    private Integer regionScore;

    @Column(name = "lifestyle_score", nullable = false, updatable = false, comment = "생활 습관 점수 (0~생활 습관 비율)")
    private Integer lifestyleScore;

    @Column(name = "survey_score", nullable = false, updatable = false, comment = "설문 점수 (0~100). 함께 답한 문항이 적으면 총점에 넣지 않음")
    private Integer surveyScore;

    @Column(name = "survey_count", nullable = false, updatable = false, comment = "두 회원이 함께 답한 설문 문항 수")
    private Integer surveyCount;

    @Column(name = "weight_id", nullable = false, updatable = false, comment = "점수를 계산한 비율 번호")
    private Long weightId;

    @Column(name = "random_yn", nullable = false, updatable = false, length = 1, comment = "점수와 상관없이 뽑았는지 여부")
    private YesNoCode isRandom;

    @Column(name = "manual_matching_id", updatable = false, comment = "수동 매칭 번호. 자동 소개면 비어 있음")
    private Long manualMatchingId;

    @Column(name = "viewed_at", comment = "프로필을 처음 본 일시")
    private LocalDateTime viewedAt;

    public static UserRecommendationEntity create(Long userId, Long targetUserId, LocalDate recommendedOn, int sortOrder,
                                                  MatchScore score, Long weightId, boolean random) {
        UserRecommendationEntity recommendation = new UserRecommendationEntity();
        recommendation.userId = userId;
        recommendation.targetUserId = targetUserId;
        recommendation.recommendedOn = recommendedOn;
        recommendation.sortOrder = sortOrder;
        recommendation.totalScore = score.total();
        recommendation.hobbyScore = score.hobby();
        recommendation.ageScore = score.age();
        recommendation.regionScore = score.region();
        recommendation.lifestyleScore = score.lifestyle();
        recommendation.surveyScore = score.survey().score();
        recommendation.surveyCount = score.survey().count();
        recommendation.weightId = weightId;
        recommendation.isRandom = random ? YesNoCode.YES : YesNoCode.NO;
        return recommendation;
    }

    /** 관리자가 이어 준 소개 */
    public static UserRecommendationEntity createManual(Long userId, Long targetUserId, LocalDate recommendedOn, int sortOrder,
                                                        MatchScore score, Long weightId, Long manualMatchingId) {
        UserRecommendationEntity recommendation = create(userId, targetUserId, recommendedOn, sortOrder, score, weightId, false);
        recommendation.manualMatchingId = manualMatchingId;
        return recommendation;
    }

    public boolean isManual() {
        return manualMatchingId != null;
    }

    /** 처음 본 시각만 남긴다 */
    public void markViewed(LocalDateTime now) {
        if (viewedAt == null) {
            viewedAt = now;
        }
    }

    @Column(name = "service_mode_code", length = 10, comment = "소개할 때의 서비스 (DATE, MATCH)")
    private ServiceModeCode serviceMode;

    /** 소개할 때의 서비스를 남긴다. 매칭 통계를 나눌 때 쓴다 */
    public UserRecommendationEntity inService(ServiceModeCode serviceMode) {
        this.serviceMode = serviceMode;
        return this;
    }
}
