package com.nova.anonymousplanet.auth.signup.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.signup.dto.v1
 * fileName : SignupApprovalSettingDto
 * author : Jinhong Min
 * date : 2026-12-29
 * description : 가입 승인제 설정 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-29      Jinhong Min      최초 생성
 * ==============================================
 */
public record SignupApprovalSettingDto() {

    @Schema(description = "가입 승인제 설정")
    public record SettingResponse(
            @Schema(description = "승인제를 쓰는지. false면 가입하면 바로 정상 회원이 된다", example = "false") boolean required
    ) {
    }

    @Schema(description = "가입 승인제 켜기·끄기 요청")
    public record SettingRequest(
            @NotNull(message = "{violation.approvalRequired.required}")
            @Schema(description = "true: 켜기, false: 끄기", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
            Boolean required
    ) {
    }
}
