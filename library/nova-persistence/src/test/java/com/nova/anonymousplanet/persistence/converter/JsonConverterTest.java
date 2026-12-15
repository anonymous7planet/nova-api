package com.nova.anonymousplanet.persistence.converter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonConverterTest {

    private final JsonMapConverter mapConverter = new JsonMapConverter();
    private final JsonListConverter listConverter = new JsonListConverter();

    @Test
    @DisplayName("저장한 값을 그대로 다시 읽는다")
    void roundTrip() {
        Map<String, Object> map = Map.of("email", "user@example.com");
        List<String> list = List.of("a", "b");

        assertThat(mapConverter.convertToEntityAttribute(mapConverter.convertToDatabaseColumn(map))).isEqualTo(map);
        assertThat(listConverter.convertToEntityAttribute(listConverter.convertToDatabaseColumn(list))).isEqualTo(list);
    }

    @Test
    @DisplayName("값이 없으면 빈 Map·List")
    void empty() {
        for (String db : new String[]{null, "", "null"}) {
            assertThat(mapConverter.convertToEntityAttribute(db)).isEmpty();
            assertThat(listConverter.convertToEntityAttribute(db)).isEmpty();
        }
    }

    @Test
    @DisplayName("깨진 JSON은 빈 값으로 바꾸지 않고 예외를 던지며, 메시지에 원본을 넣지 않는다")
    void broken() {
        assertThatThrownBy(() -> mapConverter.convertToEntityAttribute("{\"secret-value"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secret-value");
        assertThatThrownBy(() -> listConverter.convertToEntityAttribute("[\"secret-value"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("secret-value");
    }
}
