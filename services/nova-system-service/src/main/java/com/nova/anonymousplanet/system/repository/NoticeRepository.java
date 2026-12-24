package com.nova.anonymousplanet.system.repository;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.repository
 * fileName : NoticeRepository
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public interface NoticeRepository extends JpaRepository<NoticeEntity, Long>, JpaSpecificationExecutor<NoticeEntity> {

    /** 목록 조건. 상태의 뜻은 NoticeEntity.statusAt 과 같다 */
    static Specification<NoticeEntity> matches(NoticeDto.SearchQuery query, LocalDateTime now) {
        return (notice, criteria, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (query.site() != null) {
                conditions.add(cb.equal(notice.get("site"), query.site()));
            }
            if (query.status() != null) {
                Path<LocalDateTime> publishAt = notice.get("publishAt");
                conditions.add(cb.equal(notice.get("visible"), query.status() == NoticeStatusCode.HIDDEN ? YesNoCode.NO : YesNoCode.YES));
                switch (query.status()) {
                    case SCHEDULED -> conditions.add(cb.greaterThan(publishAt, now));
                    case ACTIVE -> conditions.add(cb.lessThanOrEqualTo(publishAt, now));
                    case HIDDEN -> { }
                }
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
