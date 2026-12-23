package com.nova.anonymousplanet.auth.member.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : SignupLimitDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 가입 인원 제한 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record SignupLimitDto() {

    @Schema(description = "가입 가능 여부. 정원이나 인원수는 알려 주지 않는다")
    public record AvailabilityResponse(
            @Schema(description = "남성이 지금 가입할 수 있는지", example = "true")
            boolean maleAvailable,
            @Schema(description = "여성이 지금 가입할 수 있는지", example = "false")
            boolean femaleAvailable,
            @Schema(description = "성별을 기타로 고른 사람이 지금 가입할 수 있는지", example = "true")
            boolean otherAvailable,
            @Schema(description = "오늘 가입자 수에 자리가 있는지. false면 성별과 관계없이 오늘은 가입할 수 없다", example = "true")
            boolean dailyAvailable
    ) {}

    @Schema(description = "가입 인원 제한 저장 요청. 보내지 않거나 null인 항목은 제한이 없어진다. 0이면 가입을 받지 않는다")
    public record UpdateRequest(
            @PositiveOrZero(message = "{violation.signupLimit.min}")
            @Schema(description = "남성 정원 (null: 제한 없음)", example = "50")
            Integer maxMale,
            @PositiveOrZero(message = "{violation.signupLimit.min}")
            @Schema(description = "여성 정원 (null: 제한 없음)", example = "50")
            Integer maxFemale,
            @PositiveOrZero(message = "{violation.signupLimit.min}")
            @Schema(description = "성별 기타 정원 (null: 제한 없음)", example = "0")
            Integer maxOther,
            @PositiveOrZero(message = "{violation.signupLimit.min}")
            @Schema(description = "하루 가입자 수, 모든 성별 합계 (null: 제한 없음)", example = "20")
            Integer maxDaily
    ) {}

    @Schema(description = "가입 인원 제한과 지금 인원")
    public record LimitResponse(
            @Schema(description = "남성 정원 (null: 제한 없음)", example = "50") Integer maxMale,
            @Schema(description = "여성 정원 (null: 제한 없음)", example = "50") Integer maxFemale,
            @Schema(description = "성별 기타 정원 (null: 제한 없음)", example = "0") Integer maxOther,
            @Schema(description = "하루 가입자 수 (null: 제한 없음)", example = "20") Integer maxDaily,
            @Schema(description = "지금 남성 회원 수 (탈퇴 제외, 정지 포함)", example = "32") long currentMale,
            @Schema(description = "지금 여성 회원 수 (탈퇴 제외, 정지 포함)", example = "41") long currentFemale,
            @Schema(description = "지금 성별 기타 회원 수 (탈퇴 제외, 정지 포함)", example = "0") long currentOther,
            @Schema(description = "오늘(한국 시간 0시부터) 가입한 회원 수. 가입하고 탈퇴한 사람도 포함", example = "7") long todayCount
    ) {}
}
