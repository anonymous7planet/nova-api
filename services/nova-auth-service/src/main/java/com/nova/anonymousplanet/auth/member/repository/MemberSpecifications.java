package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : MemberSpecifications
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 검색 조건. 값이 있는 조건만 AND 로 묶는다. 관리자 계정은 항상 뺀다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class MemberSpecifications {

    private static final char ESCAPE = '!';

    public static Specification<UserProfileEntity> matches(AdminMemberDto.SearchQuery query) {
        return (profile, criteria, cb) -> {
            Path<Object> user = profile.get("user");
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(user.get("role"), UserRoleCode.USER));
            if (query.nickname() != null && !query.nickname().isBlank()) {
                conditions.add(cb.like(profile.get("nickname"), "%" + escapeLike(query.nickname().trim()) + "%", ESCAPE));
            }
            if (query.status() != null) {
                conditions.add(cb.equal(user.get("status"), query.status()));
            }
            if (query.gender() != null) {
                conditions.add(cb.equal(profile.get("gender"), query.gender()));
            }
            if (query.serviceMode() != null) {
                conditions.add(cb.equal(profile.get("serviceMode"), query.serviceMode()));
                if (query.serviceMode() != ServiceModeCode.NONE) { // UserProfileEntity.getUsedServiceMode 와 같은 기준
                    conditions.add(cb.equal(profile.get("datingEnabled"), YesNoCode.YES));
                }
            }
            if (query.memberType() != null) {
                conditions.add(switch (query.memberType()) { // 가입 승인 대기(NONE)는 어디에도 넣지 않는다
                    case GENERAL -> cb.and(cb.equal(profile.get("datingEnabled"), YesNoCode.NO), cb.notEqual(profile.get("serviceMode"), ServiceModeCode.NONE));
                    case DATE -> usesDating(profile, cb, ServiceModeCode.DATE);
                    case MATCH -> usesDating(profile, cb, ServiceModeCode.MATCH);
                });
            }
            if (query.approval() != null) {
                Predicate pending = cb.equal(user.get("status"), UserStatusCode.PENDING);
                conditions.add(switch (query.approval()) { // UserProfileEntity.getApproval 과 같은 기준
                    case WAITING -> cb.and(pending, cb.isNull(profile.get("rejectedAt")));
                    case REJECTED -> cb.and(pending, cb.isNotNull(profile.get("rejectedAt")));
                    case APPROVED -> cb.notEqual(user.get("status"), UserStatusCode.PENDING);
                });
            }
            Path<LocalDateTime> joinedAt = user.get("createdAt");
            if (query.joinedFrom() != null) {
                conditions.add(cb.greaterThanOrEqualTo(joinedAt, query.joinedFrom().atStartOfDay()));
            }
            if (query.joinedTo() != null) {
                conditions.add(cb.lessThan(joinedAt, query.joinedTo().plusDays(1).atStartOfDay())); // 끝 날짜도 포함
            }
            Path<LocalDate> birthDate = profile.get("birthDate");
            if (query.bornAfter() != null) {
                conditions.add(cb.greaterThan(birthDate, query.bornAfter()));
            }
            if (query.bornUntil() != null) {
                conditions.add(cb.lessThanOrEqualTo(birthDate, query.bornUntil()));
            }
            if (query.cityHash() != null) {
                conditions.add(cb.equal(user.get("privacy").get("cityHash"), query.cityHash()));
            }
            if (query.reported() != null) {
                Path<Integer> reportCount = user.get("reportCount");
                conditions.add(query.reported() ? cb.greaterThan(reportCount, 0) : cb.equal(reportCount, 0));
            }
            Path<LocalDateTime> lastLoginAt = user.get("lastLoginAt");
            if (query.lastLoginFrom() != null) {
                conditions.add(cb.greaterThanOrEqualTo(lastLoginAt, query.lastLoginFrom().atStartOfDay()));
            }
            if (query.lastLoginTo() != null) {
                conditions.add(cb.lessThan(lastLoginAt, query.lastLoginTo().plusDays(1).atStartOfDay()));
            }
            return cb.and(conditions.toArray(Predicate[]::new));
        };
    }

    private static Predicate usesDating(Path<UserProfileEntity> profile, CriteriaBuilder cb, ServiceModeCode mode) {
        return cb.and(cb.equal(profile.get("datingEnabled"), YesNoCode.YES), cb.equal(profile.get("serviceMode"), mode));
    }

    /** 맞선 회원을 뺀다. 맞선 회원 목록은 관리자 이상만 본다 */
    public static Specification<UserProfileEntity> notMatchMember() {
        return (profile, criteria, cb) -> cb.not(usesDating(profile, cb, ServiceModeCode.MATCH));
    }

    /** 탈퇴 뒤 개인정보를 지운 회원을 뺀다 */
    public static Specification<UserProfileEntity> notPurged() {
        return (profile, criteria, cb) -> cb.isNull(profile.get("user").get("purgedAt"));
    }

    /** 이메일 또는 휴대폰의 검색용 해시가 같은 회원 */
    public static Specification<UserProfileEntity> hasContactHash(String hash) {
        return (profile, criteria, cb) -> {
            Path<Object> user = profile.get("user");
            return cb.and(cb.equal(user.get("role"), UserRoleCode.USER),
                    cb.or(cb.equal(user.get("emailHash"), hash), cb.equal(user.get("phoneNumberHash"), hash)));
        };
    }

    /** 검색어의 %, _ 를 글자 그대로 찾는다 */
    static String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
