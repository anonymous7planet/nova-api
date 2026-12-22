package com.nova.anonymousplanet.web.validation.fixture.bad;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

/** 규칙을 어긴 요청 (직접 쓴 문구, 없는 키) */
public record BadRequest(
        @NotBlank(message = "이름은 필수입니다.") String name,
        @NotBlank(message = "{violation.nothing.here}") String nickname) {

    @AssertTrue(message = "직접 쓴 문구")
    public boolean isValid() {
        return true;
    }
}
