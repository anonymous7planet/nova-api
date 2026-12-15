package com.nova.anonymousplanet.core.util;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.common.InvalidEnumCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** ArrayUtils, RecordMapper, PathUtils, EnumUtils, JsonUtils.fromJson */
class CommonUtilsTest {

    public record Sample(String email, String password, String nickname) {}

    @Test
    @DisplayName("ArrayUtils: 합치면서 중복을 제거하고, 한쪽이 null이어도 같은 규칙을 지킨다")
    void concatDistinct() {
        assertThat(ArrayUtils.concatDistinct(new String[]{"a", "b"}, "b", "c")).containsExactly("a", "b", "c");
        assertThat(ArrayUtils.concatDistinct(new String[]{"a", "a"}, (String[]) null)).containsExactly("a");
        assertThat(ArrayUtils.concatDistinct(null, "b", "b")).containsExactly("b");
        assertThat(ArrayUtils.concatDistinct(null, (String[]) null)).isEmpty();
    }

    @Test
    @DisplayName("RecordMapper: 제외한 필드는 빼고, 제외 이름이 중복돼도 실패하지 않는다")
    void recordToMap() {
        assertThat(RecordMapper.toMap(new Sample("e", "p", null), "password", "password"))
                .containsOnlyKeys("email", "nickname")
                .containsEntry("nickname", "");
    }

    @Test
    @DisplayName("PathUtils: 경로 매칭과 서비스명 추출")
    void path() {
        assertThat(PathUtils.match("/api/v1/**", "/api/v1/users/1")).isTrue();
        assertThat(PathUtils.match("/api/v1/**", "/api/v2/users")).isFalse();
        assertThat(PathUtils.match(null, "/api")).isFalse();
        assertThat(PathUtils.extractServiceName("/api/auth/v1")).isEqualTo("auth");
        assertThat(PathUtils.extractServiceName("/api//v1")).isEqualTo("unknown");
        assertThat(PathUtils.extractServiceName("/health")).isEqualTo("unknown");
    }

    @Test
    @DisplayName("EnumUtils: 코드로 찾고, 없는 코드는 예외")
    void enumFromCode() {
        YesNoCode first = YesNoCode.values()[0];
        assertThat(EnumUtils.fromCode(YesNoCode.class, first.getCode())).isSameAs(first);
        assertThatThrownBy(() -> YesNoCode.fromCode("없는코드")).isInstanceOf(InvalidEnumCodeException.class);
    }

    @Test
    @DisplayName("JsonUtils.fromJson: null·빈 문자열·깨진 JSON은 Optional.empty()")
    void fromJson() {
        assertThat(JsonUtils.fromJson(null, Sample.class)).isEmpty();
        assertThat(JsonUtils.fromJson(" ", Sample.class)).isEmpty();
        assertThat(JsonUtils.fromJson("{broken", Sample.class)).isEmpty();
        assertThat(JsonUtils.fromJson("{\"email\":\"e\"}", Sample.class)).get().extracting(Sample::email).isEqualTo("e");
    }
}
