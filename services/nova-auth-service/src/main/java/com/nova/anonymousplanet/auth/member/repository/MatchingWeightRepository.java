package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : MatchingWeightRepository
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public interface MatchingWeightRepository extends JpaRepository<MatchingWeightEntity, Long> {

    Optional<MatchingWeightEntity> findFirstByOrderByIdDesc();

    /** 지금 쓰는 비율 */
    default MatchingWeightEntity getCurrent() {
        return findFirstByOrderByIdDesc().orElseThrow(() ->
                new IllegalStateException("tb_matching_weight 에 줄이 없습니다. Flyway V36 이 만든 줄을 지우지 않았는지 확인하세요."));
    }
}
