package com.nova.anonymousplanet.auth.member.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : BlockDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record BlockDto() {

    @Schema(description = "회원 차단 요청")
    public record CreateRequest(
            @Schema(description = "차단할 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @NotBlank(message = "{violation.block.target.required}")
            @Size(max = 40, message = "{violation.block.target.size}")
            String userUuid
    ) {
    }

    @Schema(description = "차단한 회원")
    public record BlockResponse(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "차단한 일시", example = "2026-12-24 10:00:00") LocalDateTime blockedAt
    ) {
    }
}
