package com.nova.anonymousplanet.web.validation.fixture.ok;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 규칙을 지킨 요청 (키 문구, 기본 문구) */
public record OkRequest(
        @NotNull(message = "{violation.body.required}") String body,
        @Size(max = 10) String memo) {
}
