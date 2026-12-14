package com.nova.anonymousplanet.persistence.configuration;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.persistence.converter.CommonConverters;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.configuration
 * fileName : NovaJpaAutoConfiguration
 * author : Jinhong Min
 * date : 2025-05-07
 * description :
 * JPA·QueryDSL 공통 설정
 * - JPAQueryFactory를 등록한다. 서비스가 직접 등록하면 그것을 쓴다.
 * - {@code @AutoConfigurationPackage}: 이 라이브러리의 공통 엔티티와 {@code @Converter(autoApply = true)} 컨버터를
 *   JPA가 찾도록 패키지를 등록한다. 서비스가 {@code @EntityScan}을 쓰지 않아도 공통 Enum 컨버터가 적용된다.
 *   (서비스가 {@code @EntityScan}을 선언하면 그 범위가 우선한다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-05-07      Jinhong Min      최초 생성 (QueryDslConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환, 공통 엔티티·컨버터 패키지 등록
 * ==============================================
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class)
@ConditionalOnClass({EntityManager.class, JPAQueryFactory.class})
@AutoConfigurationPackage(basePackageClasses = {BaseEntity.class, CommonConverters.class})
public class NovaJpaAutoConfiguration {

    @Bean
    @ConditionalOnBean(EntityManagerFactory.class)
    @ConditionalOnMissingBean
    public JPAQueryFactory jpaQueryFactory(EntityManager entityManager) {
        return new JPAQueryFactory(entityManager);
    }
}
