package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : MatchingWeightEntity
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율. 고치지 않고 바꿀 때마다 새로 추가하며, 번호가 가장 큰 것이 지금 쓰는 비율이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_matching_weight")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MatchingWeightEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "weight_id")
    private Long id;

    @Column(name = "hobby", nullable = false, updatable = false, comment = "관심사 비율. 네 비율을 더하면 100")
    private Integer hobby;

    @Column(name = "age", nullable = false, updatable = false, comment = "나이 비율")
    private Integer age;

    @Column(name = "region", nullable = false, updatable = false, comment = "사는 곳 비율")
    private Integer region;

    @Column(name = "lifestyle", nullable = false, updatable = false, comment = "생활 습관 비율")
    private Integer lifestyle;

    public static MatchingWeightEntity create(MatchingWeightDto.UpdateRequest request) {
        MatchingWeightEntity weight = new MatchingWeightEntity();
        weight.hobby = request.hobby();
        weight.age = request.age();
        weight.region = request.region();
        weight.lifestyle = request.lifestyle();
        return weight;
    }

    public boolean isSame(MatchingWeightDto.UpdateRequest request) {
        return hobby.equals(request.hobby()) && age.equals(request.age()) && region.equals(request.region()) && lifestyle.equals(request.lifestyle());
    }
}
