package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.auth.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.auth.member.entity.UserIntroductionEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.PersistentClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DB 컬럼 주석이 표준 @Column(comment) 로 옮긴 뒤에도 그대로 들어가는지 확인 (Hibernate @Comment 대체)
 * - DB 없이 Hibernate 매핑 정보만 만든다
 */
class EntityColumnCommentTest {

    private StandardServiceRegistry registry;

    @AfterEach
    void close() {
        if (registry != null) {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }

    private Map<String, String> comments(Class<?> entity) {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                // Spring Boot 기본 이름 규칙과 같게 (birthDate → birth_date)
                .applySetting("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .build();
        Metadata metadata = new MetadataSources(registry)
                .addAnnotatedClasses(UserEntity.class, UserPrivacyEntity.class, UserProfileEntity.class,
                        UserProfileImageEntity.class, UserIdealEntity.class, UserIntroductionEntity.class)
                .buildMetadata();
        PersistentClass binding = metadata.getEntityBinding(entity.getName());
        Map<String, String> result = new HashMap<>();
        for (Column column : binding.getTable().getColumns()) {
            result.put(column.getName(), column.getComment());
        }
        return result;
    }

    @Test
    @DisplayName("@Column(comment) 로 옮긴 주석이 컬럼에 들어간다 (@Column 이 원래 있던 필드)")
    void commentOnExistingColumn() {
        assertThat(comments(UserEntity.class)).containsEntry("user_uuid", "외부 노출용 고유 식별값");
    }

    @Test
    @DisplayName("@Column 이 없던 필드도 주석이 들어가고 컬럼 이름은 그대로다")
    void commentOnFieldWithoutColumn() {
        Map<String, String> comments = comments(UserProfileEntity.class);

        assertThat(comments).containsEntry("birth_date", "생년월일");
        assertThat(comments).containsEntry("elementary_school", "출신 초등학교");
    }
}
