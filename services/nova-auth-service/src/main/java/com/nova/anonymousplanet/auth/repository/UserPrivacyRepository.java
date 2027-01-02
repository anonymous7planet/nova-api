package com.nova.anonymousplanet.auth.repository;

import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.repository
 * fileName : UserPrivacyRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 개인정보의 시/도 해시 채우기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserPrivacyRepository extends Repository<UserPrivacyEntity, Long> {

    /** 시/도 해시가 없는 회원 (회원 번호 순) */
    @Query("""
            select new com.nova.anonymousplanet.auth.repository.UserPrivacyRepository$City(p.userId, p.city)
            from UserPrivacyEntity p where p.userId > :afterId and p.cityHash is null order by p.userId
            """)
    List<City> findWithoutCityHash(@Param("afterId") Long afterId, Limit limit);

    /** 읽은 뒤 회원이 주소를 바꿨으면 덮어쓰지 않는다 */
    @Transactional
    @Modifying
    @Query("update UserPrivacyEntity p set p.cityHash = :hash where p.userId = :userId and p.cityHash is null and p.city = :city")
    void fillCityHash(@Param("userId") Long userId, @Param("city") String city, @Param("hash") String hash);

    /** 이름 해시가 없는 회원 (회원 번호 순) */
    @Query("""
            select new com.nova.anonymousplanet.auth.repository.UserPrivacyRepository$Name(p.userId, p.name)
            from UserPrivacyEntity p where p.userId > :afterId and p.nameHash is null order by p.userId
            """)
    List<Name> findWithoutNameHash(@Param("afterId") Long afterId, Limit limit);

    @Transactional
    @Modifying
    @Query("update UserPrivacyEntity p set p.nameHash = :hash where p.userId = :userId and p.nameHash is null")
    void fillNameHash(@Param("userId") Long userId, @Param("hash") String hash);

    /** 이름이 정확히 같은 회원의 번호 */
    @Query("select p.userId from UserPrivacyEntity p where p.nameHash = :hash")
    List<Long> findUserIdsByNameHash(@Param("hash") String hash);

    record Name(Long userId, String name) {
    }

    record City(Long userId, String city) {
    }
}
