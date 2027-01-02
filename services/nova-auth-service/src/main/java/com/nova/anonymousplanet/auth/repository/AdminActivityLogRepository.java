package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.entity.AdminActivityLogEntity;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : AdminActivityLogRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface AdminActivityLogRepository extends JpaRepository<AdminActivityLogEntity, Long>, JpaSpecificationExecutor<AdminActivityLogEntity> {

    /** 기준보다 오래된 기록을 정해진 수만큼 지운다 */
    @Transactional
    @Modifying
    @Query(value = "delete from tb_admin_activity_log where occurred_at < :before limit :size", nativeQuery = true)
    int deleteOlderThan(@Param("before") LocalDateTime before, @Param("size") int size);

    /** 조회 조건. null 인 조건은 쓰지 않는다 */
    static Specification<AdminActivityLogEntity> matches(AdminActivityDto.SearchQuery query) {
        return matches(query, null);
    }

    /** @param memberTargets 닉네임·이름으로 찾은 회원 uuid. null 이면 조건 없음, 비어 있으면 맞는 기록이 없다 */
    static Specification<AdminActivityLogEntity> matches(AdminActivityDto.SearchQuery query, Collection<String> memberTargets) {
        return (log, criteria, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (query.loginId() != null) {
                conditions.add(cb.equal(log.get("adminLoginId"), query.loginId()));
            }
            if (query.action() != null) {
                conditions.add(cb.equal(log.get("action"), query.action()));
            }
            if (query.target() != null) {
                conditions.add(cb.equal(log.get("target"), query.target()));
            }
            if (memberTargets != null) {
                conditions.add(memberTargets.isEmpty() ? cb.disjunction() : log.get("target").in(memberTargets));
            }
            Path<LocalDateTime> occurredAt = log.get("occurredAt");
            if (query.from() != null) {
                conditions.add(cb.greaterThanOrEqualTo(occurredAt, query.from().atStartOfDay()));
            }
            if (query.to() != null) {
                conditions.add(cb.lessThan(occurredAt, query.to().plusDays(1).atStartOfDay())); // 끝 날짜도 포함
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
