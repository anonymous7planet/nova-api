package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : MatchingWeightDto
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 관리 API 의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public record MatchingWeightDto() {

    @Schema(name = "MatchingWeightUpdateRequest", description = "소개 점수 비율 변경. 네 비율을 더하면 100이어야 한다")
    public record UpdateRequest(
            @Schema(description = "관심사 비율 (0~100)", example = "40")
            @NotNull(message = "{violation.matchingWeight.range}")
            @Min(value = 0, message = "{violation.matchingWeight.range}")
            @Max(value = 100, message = "{violation.matchingWeight.range}")
            Integer hobby,
            @Schema(description = "나이 비율 (0~100)", example = "25")
            @NotNull(message = "{violation.matchingWeight.range}")
            @Min(value = 0, message = "{violation.matchingWeight.range}")
            @Max(value = 100, message = "{violation.matchingWeight.range}")
            Integer age,
            @Schema(description = "사는 곳 비율 (0~100)", example = "20")
            @NotNull(message = "{violation.matchingWeight.range}")
            @Min(value = 0, message = "{violation.matchingWeight.range}")
            @Max(value = 100, message = "{violation.matchingWeight.range}")
            Integer region,
            @Schema(description = "생활 습관(흡연·음주·종교) 비율 (0~100)", example = "15")
            @NotNull(message = "{violation.matchingWeight.range}")
            @Min(value = 0, message = "{violation.matchingWeight.range}")
            @Max(value = 100, message = "{violation.matchingWeight.range}")
            Integer lifestyle
    ) {
        public int total() {
            return hobby + age + region + lifestyle;
        }
    }

    @Schema(name = "MatchingWeightResponse", description = "지금 쓰는 소개 점수 비율")
    public record WeightResponse(
            @Schema(description = "비율 번호. 바꿀 때마다 커진다", example = "3") Long weightId,
            @Schema(description = "관심사 비율", example = "40") int hobby,
            @Schema(description = "나이 비율", example = "25") int age,
            @Schema(description = "사는 곳 비율", example = "20") int region,
            @Schema(description = "생활 습관(흡연·음주·종교) 비율", example = "15") int lifestyle,
            @Schema(description = "이 비율을 쓰기 시작한 일시", example = "2026-12-26 10:00:00") LocalDateTime startedAt
    ) {
        public static WeightResponse from(MatchingWeightEntity weight) {
            return new WeightResponse(weight.getId(), weight.getHobby(), weight.getAge(), weight.getRegion(), weight.getLifestyle(), weight.getCreatedAt());
        }
    }
}
