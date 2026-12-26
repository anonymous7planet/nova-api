package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.DatingItemCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : MemberModeDto
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 내 모드 조회와 켜기·끄기의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public final class MemberModeDto {

    private MemberModeDto() {
    }

    @Schema(name = "MemberModeChangeRequest", description = "모드 켜기·끄기")
    public record ChangeRequest(
            @NotNull(message = "{violation.modeEnabled.required}")
            @Schema(description = "켜려면 true, 끄려면 false", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
            Boolean enabled,

            @Schema(description = "선택. 소개팅/맞선을 켤 때 쓸 서비스 (DATE: 소개팅, MATCH: 맞선). selectable 에 있는 값만. 없으면 전에 고른 값이나 나이에 맞는 값", example = "MATCH")
            ServiceModeCode serviceMode
    ) {
    }

    @Schema(name = "MemberModesResponse", description = "내 모드")
    public record ModesResponse(
            @Schema(description = "친구찾기를 켰는지", example = "true") boolean friendEnabled,
            @Schema(description = "소개팅/맞선을 켰는지", example = "false") boolean datingEnabled,
            @Schema(description = "소개팅/맞선을 켤 수 있는지. 성별이 남성·여성이 아니면 false", example = "true") boolean datingAvailable,
            @Schema(description = "소개팅/맞선 중 쓰는 서비스 (DATE: 소개팅, MATCH: 맞선). 꺼져 있으면 켰을 때 쓸 서비스", example = "DATE") ServiceModeCode serviceMode,
            @Schema(description = "내 나이에 고를 수 있는 서비스", example = "[\"DATE\", \"MATCH\"]") List<ServiceModeCode> selectable,
            @Schema(description = "고를 수 있는 서비스마다 더 채워야 하는 항목") List<RequirementResponse> requirements
    ) {
    }

    @Schema(name = "MemberModeRequirementResponse", description = "서비스를 쓰려면 더 채워야 하는 항목")
    public record RequirementResponse(
            @Schema(description = "서비스 (DATE: 소개팅, MATCH: 맞선)", example = "DATE") ServiceModeCode serviceMode,
            @Schema(description = "모자란 항목. 비어 있으면 바로 켤 수 있다. 이미 켠 회원은 다 채울 때까지 소개가 멈춘다", example = "[\"PHOTO\", \"PREFERENCE\"]") List<DatingItemCode> missingItems
    ) {
    }
}
