package com.nova.anonymousplanet.persistence.util.querydsl;

import com.querydsl.core.types.Order;
import com.querydsl.core.types.OrderSpecifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QueryDslUtilsTest {

    static class Sample {
        String name;
    }

    @Test
    @DisplayName("허용한 필드로만 정렬을 만든다")
    void sortedOrder() {
        OrderSpecifier<?> order = QueryDslUtils.getSortedOrder(Sample.class, "sample", "name", false, Set.of("name"));

        assertThat(order.getOrder()).isEqualTo(Order.DESC);
        assertThat(order.getTarget()).hasToString("sample.name");
        assertThatThrownBy(() -> QueryDslUtils.getSortedOrder(Sample.class, "sample", "password", true, Set.of("name")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
