package com.nova.anonymousplanet.member.dto;

import tools.jackson.databind.json.JsonMapper;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("프로필 수정의 사는 곳 검증")
class ProfileRegionValidationTest {

    @Test
    @DisplayName("목록에 없는 구·군은 district 항목의 오류다")
    void district() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(new MemberProfileDto.BasicGroup("닉네임", "서울", "마포구"))).isEmpty();
            assertThat(validator.validate(new MemberProfileDto.BasicGroup("닉네임", "서울", "마포")))
                    .extracting(v -> v.getPropertyPath().toString()).containsExactly("district");
            assertThat(new MemberProfileDto.BasicGroup("닉네임", "서울특별시", "마포구").city()).isEqualTo("서울");
        }
    }

    @Test
    @DisplayName("저장돼 있거나 새로 보낸 이상형의 긴 시·도 이름은 목록 이름으로 읽는다")
    void preferenceCities() {
        PreferenceDto.Preference preference = JsonMapper.builder().build().readValue("{\"cities\":[\"서울특별시\",\"서울\",\"광주광역시\"]}", PreferenceDto.Preference.class);

        assertThat(preference.cities()).containsExactly("서울", "전남광주");
    }
}
