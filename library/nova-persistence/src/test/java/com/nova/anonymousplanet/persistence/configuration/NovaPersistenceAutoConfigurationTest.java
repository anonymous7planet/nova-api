package com.nova.anonymousplanet.persistence.configuration;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.persistence.converter.CommonConverters;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.querydsl.jpa.impl.JPAQueryFactory;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.Metamodel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypes;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypesScanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.configuration
 * fileName : NovaPersistenceAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * nova-persistence auto-configuration(QueryDSL·Auditing·암호화·공통 엔티티 패키지)이
 * 조건에 맞게 켜지고, 서비스가 직접 등록한 빈은 덮어쓰지 않는지 검증
 * (실제 DB 없이 EntityManagerFactory는 Mock으로 대신한다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaPersistenceAutoConfigurationTest {

    /** 테스트 전용 값 (32바이트). 실제 설정 값이 아니다. */
    private static final String TEST_KEY = "test-only-key-0123456789abcdefgh";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    NovaJpaAutoConfiguration.class,
                    NovaJpaAuditingAutoConfiguration.class,
                    NovaEncryptionAutoConfiguration.class));

    private ApplicationContextRunner withJpa() {
        EntityManagerFactory emf = mock(EntityManagerFactory.class);
        when(emf.getMetamodel()).thenReturn(mock(Metamodel.class));
        return runner
                .withBean(EntityManagerFactory.class, () -> emf)
                .withBean(EntityManager.class, () -> mock(EntityManager.class));
    }

    @Test
    @DisplayName("JPA가 있으면 JPAQueryFactory와 JPA Auditing을 등록한다")
    void jpaBeans() {
        withJpa().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(JPAQueryFactory.class);
            assertThat(context).hasBean("jpaAuditingHandler");
        });
    }

    @Test
    @DisplayName("JPA(EntityManagerFactory)가 없으면 JPA 관련 빈을 만들지 않는다")
    void noJpa() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(JPAQueryFactory.class);
            assertThat(context).doesNotHaveBean("jpaAuditingHandler");
        });
    }

    @Test
    @DisplayName("서비스가 JPAQueryFactory를 직접 등록하면 그것을 쓴다")
    void customQueryFactoryWins() {
        JPAQueryFactory custom = new JPAQueryFactory(mock(EntityManager.class));
        withJpa().withBean("customQueryFactory", JPAQueryFactory.class, () -> custom)
                .run(context -> assertThat(context.getBean(JPAQueryFactory.class)).isSameAs(custom));
    }

    @Test
    @DisplayName("공통 엔티티·컨버터 패키지를 등록해 서비스가 @EntityScan 없이도 공통 컨버터를 쓸 수 있다")
    void registersLibraryPackages() {
        withJpa().run(context -> assertThat(AutoConfigurationPackages.get(context.getBeanFactory()))
                .contains(BaseEntity.class.getPackageName(), CommonConverters.class.getPackageName()));
    }

    @Test
    @DisplayName("등록한 패키지를 Boot의 JPA 스캐너로 읽으면 공통 엔티티와 autoApply 컨버터가 잡힌다")
    void libraryPackagesContainManagedTypes() {
        withJpa().run(context -> {
            String[] packages = AutoConfigurationPackages.get(context.getBeanFactory()).toArray(String[]::new);
            // Boot(HibernateJpaConfiguration)가 @EntityScan이 없을 때 쓰는 것과 같은 방식으로 스캔한다
            PersistenceManagedTypes managedTypes = new PersistenceManagedTypesScanner(new DefaultResourceLoader()).scan(packages);
            assertThat(managedTypes.getManagedClassNames())
                    .contains(BaseEntity.class.getName(),
                            CommonConverters.YesNoCodeConverter.class.getName(),
                            CommonConverters.LoginProviderCodeConverter.class.getName(),
                            CommonConverters.UserStatusCodeConverter.class.getName());
        });
    }

    @Test
    @DisplayName("암호화 키가 설정되면 EncryptionProvider를 만들고, 없으면 만들지 않는다")
    void encryptionProvider() {
        runner.withPropertyValues("nova.secret.encryption.key=" + TEST_KEY, "nova.secret.encryption.salt=test-salt")
                .run(context -> assertThat(context).hasSingleBean(EncryptionProvider.class));
        runner.run(context -> assertThat(context).doesNotHaveBean(EncryptionProvider.class));
    }

    @Test
    @DisplayName("설정에 ${환경 변수}만 적혀 있고 환경 변수가 없으면 salt·키 모두 시작에 실패한다")
    void encryptionFailsWhenEnvironmentVariableIsMissing() {
        runner.withPropertyValues("nova.secret.encryption.key=" + TEST_KEY, "nova.secret.encryption.salt=${NOT_SET_SALT}")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("nova.secret.encryption.salt"));
        runner.withPropertyValues("nova.secret.encryption.key=${NOT_SET_KEY}", "nova.secret.encryption.salt=test-salt")
                .run(context -> assertThat(context).hasFailed()); // 키는 빈 등록 조건을 볼 때 Spring 이 먼저 막는다
    }

    @Test
    @DisplayName("imports 파일에 nova-persistence auto-configuration 3개가 모두 등록되어 있다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(NovaJpaAutoConfiguration.class.getName(),
                        NovaJpaAuditingAutoConfiguration.class.getName(),
                        NovaEncryptionAutoConfiguration.class.getName());
    }
}
