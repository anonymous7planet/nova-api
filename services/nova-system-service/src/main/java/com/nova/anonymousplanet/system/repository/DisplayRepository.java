package com.nova.anonymousplanet.system.repository;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.repository
 * fileName : DisplayRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface DisplayRepository extends JpaRepository<DisplayEntity, Long>, JpaSpecificationExecutor<DisplayEntity> {

    /** 지금 띄울 것. 순서가 같으면 나중에 만든 것이 먼저다 */
    @Query("""
            select d from DisplayEntity d
            where d.site = :site and d.visible = :visible and d.startAt <= :now and d.endAt > :now
              and d.audience in :audiences and d.shape in :shapes
            order by d.sortOrder, d.id desc
            """)
    List<DisplayEntity> findActive(@Param("site") DisplaySiteCode site, @Param("visible") YesNoCode visible, @Param("now") LocalDateTime now,
                                   @Param("audiences") Collection<DisplayAudienceCode> audiences,
                                   @Param("shapes") Collection<DisplayShapeCode> shapes, Limit limit);

    /** 관리자 목록 조건. 상태의 뜻은 DisplayEntity.statusAt 과 같다 */
    static Specification<DisplayEntity> matches(AdminDisplayDto.SearchQuery query, LocalDateTime now) {
        return (display, criteria, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (query.site() != null) {
                conditions.add(cb.equal(display.get("site"), query.site()));
            }
            if (query.shape() != null) {
                conditions.add(cb.equal(display.get("shape"), query.shape()));
            }
            if (query.contentType() != null) {
                conditions.add(cb.equal(display.get("contentType"), query.contentType()));
            }
            if (query.status() != null) {
                Path<LocalDateTime> startAt = display.get("startAt");
                Path<LocalDateTime> endAt = display.get("endAt");
                conditions.add(cb.equal(display.get("visible"), query.status() == DisplayStatusCode.HIDDEN ? YesNoCode.NO : YesNoCode.YES));
                switch (query.status()) {
                    case SCHEDULED -> conditions.add(cb.greaterThan(startAt, now));
                    case ACTIVE -> {
                        conditions.add(cb.lessThanOrEqualTo(startAt, now));
                        conditions.add(cb.greaterThan(endAt, now));
                    }
                    case ENDED -> conditions.add(cb.lessThanOrEqualTo(endAt, now));
                    case HIDDEN -> { }
                }
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
