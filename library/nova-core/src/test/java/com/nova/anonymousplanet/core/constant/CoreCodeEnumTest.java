package com.nova.anonymousplanet.core.constant;

import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 공통 코드 Enum(nova-core) 형식 검사와 JSON 입출력 검사
 */
class CoreCodeEnumTest {

    private final JsonMapper jsonMapper = NovaJacksonAutoConfiguration.applyNovaDefaults(JsonMapper.builder()).build();

    @ParameterizedTest
    @ValueSource(classes = {AdminRoleCode.class, DisplayTypeCode.class, GenderCode.class, LanguageCode.class,
            LoginProviderCode.class, UserRoleCode.class, UserStatusCode.class, YesNoCode.class})
    @DisplayName("공통 코드 Enum은 형식 규칙(코드·설명·중복·fromCode)을 지킨다")
    @SuppressWarnings({"unchecked", "rawtypes"})
    void followsConvention(Class<?> enumType) {
        List<String> violations = BaseEnumVerifier.verify((Class) enumType);
        assertEquals(List.of(), violations, () -> String.join(System.lineSeparator(), violations));
    }

    record Holder(GenderCode gender, UserRoleCode role, DisplayTypeCode displayType) {
    }

    @Test
    @DisplayName("JSON 응답에는 Enum 이름이 아니라 코드 값이 나간다 (요청과 같은 값)")
    void writesCode() {
        String json = jsonMapper.writeValueAsString(new Holder(GenderCode.MALE, UserRoleCode.USER, DisplayTypeCode.TOAST));

        assertThat(json).isEqualTo("{\"gender\":\"M\",\"role\":\"ROLE_USER\",\"displayType\":\"TOAST\"}");
    }

    @Test
    @DisplayName("JSON 요청의 코드 값은 Enum으로 바뀌고, 응답으로 쓴 값을 그대로 다시 읽을 수 있다")
    void readsCode() {
        Holder holder = new Holder(GenderCode.FEMALE, UserRoleCode.ADMIN, DisplayTypeCode.ALERT);

        assertThat(jsonMapper.readValue(jsonMapper.writeValueAsString(holder), Holder.class)).isEqualTo(holder);
    }

    @Test
    @DisplayName("Enum 이름(MALE)이나 없는 코드는 요청 값으로 받지 않는다")
    void rejectsName() {
        assertThatThrownBy(() -> jsonMapper.readValue("{\"gender\":\"MALE\"}", Holder.class))
                .hasRootCauseInstanceOf(InvalidEnumCodeException.class);
    }

    @Test
    @DisplayName("언어 코드는 i18n과 같은 ISO 639-1 코드를 쓴다 (중국어 ZH)")
    void languageCodes() {
        assertThat(LanguageCode.fromCode("ZH")).isEqualTo(LanguageCode.CHINESE);
        assertThat(List.of(LanguageCode.values())).extracting(LanguageCode::getCode).containsExactly("KO", "EN", "JA", "ZH");
    }
}
