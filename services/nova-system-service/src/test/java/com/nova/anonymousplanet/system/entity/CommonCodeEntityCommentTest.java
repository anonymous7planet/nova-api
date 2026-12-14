package com.nova.anonymousplanet.system.entity;

import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.mapping.Column;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 공통 코드 테이블 주석이 표준 @Column·@JoinColumn(comment) 로 들어가는지 확인 (Hibernate @Comment 대체)
 */
class CommonCodeEntityCommentTest {

    @Test
    @DisplayName("일반 컬럼과 외래 키 컬럼(@JoinColumn) 모두 주석이 들어간다")
    void columnComments() {
        StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        try {
            Metadata metadata = new MetadataSources(registry).addAnnotatedClass(CommonCodeEntity.class).buildMetadata();
            Map<String, String> comments = new HashMap<>();
            for (Column column : metadata.getEntityBinding(CommonCodeEntity.class.getName()).getTable().getColumns()) {
                comments.put(column.getName(), column.getComment());
            }

            assertThat(comments).containsEntry("code_id", "코드 식별자 (예: H_SOCCER, REL_CHRISTIAN)");
            assertThat(comments).containsEntry("parent_code_id", "부모 코드 ID (계층형 구조)");
        } finally {
            StandardServiceRegistryBuilder.destroy(registry);
        }
    }
}
