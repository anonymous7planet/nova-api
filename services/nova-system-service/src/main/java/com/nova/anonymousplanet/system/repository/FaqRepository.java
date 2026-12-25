package com.nova.anonymousplanet.system.repository;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.repository
 * fileName : FaqRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ) 저장소
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface FaqRepository extends JpaRepository<FaqEntity, Long>, JpaSpecificationExecutor<FaqEntity> {

    static Specification<FaqEntity> matches(FaqDto.SearchQuery query) {
        return (faq, criteria, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (query.site() != null) {
                conditions.add(cb.equal(faq.get("site"), query.site()));
            }
            if (query.category() != null) {
                conditions.add(cb.equal(faq.get("category"), query.category()));
            }
            if (query.visible() != null) {
                conditions.add(cb.equal(faq.get("visible"), query.visible() ? YesNoCode.YES : YesNoCode.NO));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }
}
