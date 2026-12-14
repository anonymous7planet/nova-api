package com.nova.anonymousplanet.persistence.configuration;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.configuration
 * fileName : NovaJpaAuditingAutoConfiguration
 * author : Jinhong Min
 * date : 2025-05-07
 * description :
 * JPA Auditing(생성·수정 일시와 작성자 자동 기록)을 켠다.
 * - 작성자 값은 서비스가 등록한 AuditorAware 빈에서 가져온다.
 * - 서비스가 직접 {@code @EnableJpaAuditing}을 선언하면(jpaAuditingHandler 빈이 있으면) 이 설정은 빠진다.
 *   그래서 빈이 두 번 등록되어 시작에 실패하는 일이 없다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-05-07      Jinhong Min      최초 생성 (JpaConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * ==============================================
 */
@AutoConfiguration(after = HibernateJpaAutoConfiguration.class)
@ConditionalOnClass(EnableJpaAuditing.class)
@ConditionalOnBean(EntityManagerFactory.class)
@ConditionalOnMissingBean(name = "jpaAuditingHandler")
@EnableJpaAuditing
public class NovaJpaAuditingAutoConfiguration {
}
