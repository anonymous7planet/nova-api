package com.nova.anonymousplanet.member.dto;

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
        }
    }
}
