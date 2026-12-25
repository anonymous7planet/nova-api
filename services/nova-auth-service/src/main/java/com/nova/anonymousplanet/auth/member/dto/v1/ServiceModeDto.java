package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : ServiceModeDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이용 서비스 요청과 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public final class ServiceModeDto {

    private ServiceModeDto() {
    }

    @Schema(name = "ServiceModeChangeRequest", description = "이용 서비스 변경")
    public record ChangeRequest(
            @NotNull(message = "{violation.serviceMode.required}")
            @Schema(description = "쓸 서비스 (FRIEND: 소개팅, MATCH: 맞선). selectable 에 있는 값만", example = "MATCH", requiredMode = Schema.RequiredMode.REQUIRED)
            ServiceModeCode serviceMode
    ) {
    }

    @Schema(name = "ServiceModeResponse", description = "내 이용 서비스")
    public record ServiceModeResponse(
            @Schema(description = "지금 쓰는 서비스 (FRIEND: 소개팅, MATCH: 맞선)", example = "FRIEND") ServiceModeCode serviceMode,
            @Schema(description = "내 나이에 고를 수 있는 서비스. 하나뿐이면 바꿀 수 없다", example = "[\"FRIEND\", \"MATCH\"]") List<ServiceModeCode> selectable
    ) {
    }
}
