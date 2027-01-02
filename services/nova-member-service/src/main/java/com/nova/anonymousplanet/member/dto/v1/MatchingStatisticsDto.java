package com.nova.anonymousplanet.member.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

import java.time.LocalDate;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : MatchingStatisticsDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 매칭 통계 요청과 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record MatchingStatisticsDto() {

    @Schema(description = "매칭 통계 조건")
    public record PeriodRequest(
            @Schema(description = "오늘을 포함한 기간 (7, 30, 90일 중 하나)", example = "30", defaultValue = "30")
            @Pattern(regexp = "7|30|90", message = "{violation.statisticsDays.choice}")
            String days,
            @Schema(description = "DATE(소개팅)나 MATCH(맞선)만 볼 때. 없으면 둘 다", example = "DATE")
            @Pattern(regexp = "DATE|MATCH", message = "{violation.statisticsService.choice}")
            String service
    ) {
        public PeriodRequest {
            days = days == null || days.isEmpty() ? "30" : days;
        }
    }

    @Schema(description = "매칭 현황")
    public record SummaryResponse(
            @Schema(description = "기간 안에 자동으로 소개한 기록") RecommendationResponse recommendations,
            @Schema(description = "기간 안에 관리자가 이어 준 소개 기록. 두 회원에게 소개하면 2로 센다") RecommendationResponse manualRecommendations,
            @Schema(description = "기간 안에 보낸 친구 요청") FriendRequestResponse friendRequests,
            @Schema(description = "자동 소개의 점수 구간별 수 (낮은 구간부터 10개)") List<ScoreResponse> scores
    ) {}

    @Schema(description = "소개 현황")
    public record RecommendationResponse(
            @Schema(description = "소개한 수", example = "300") long total,
            @Schema(description = "그중 프로필을 본 수", example = "180") long viewed,
            @Schema(description = "그중 친구 요청을 보낸 수", example = "60") long requested,
            @Schema(description = "프로필 열람률 (%). 소개가 없으면 null", example = "60.0") Double viewRate,
            @Schema(description = "요청률 (%). 소개한 수 중 친구 요청을 보낸 비율. 소개가 없으면 null", example = "20.0") Double requestRate
    ) {}

    @Schema(description = "친구 요청 현황. 결과 6가지를 더하면 total 이다")
    public record FriendRequestResponse(
            @Schema(description = "보낸 요청 수", example = "50") long total,
            @Schema(description = "수락된 수. 나중에 친구를 삭제한 것도 포함. 삭제한 뒤 다시 요청하면 다시 요청한 결과로 센다", example = "20") long accepted,
            @Schema(description = "거절된 수", example = "10") long rejected,
            @Schema(description = "답을 기다리는 수", example = "10") long pending,
            @Schema(description = "7일 동안 답이 없어 끝난 수", example = "5") long expired,
            @Schema(description = "보낸 사람이 취소한 수", example = "3") long cancelled,
            @Schema(description = "답하기 전에 차단·신고로 끝난 수", example = "2") long separated,
            @Schema(description = "수락률 (%). 답을 기다리는 요청은 빼고 계산한다. 결과가 나온 요청이 없으면 null", example = "50.0") Double acceptanceRate
    ) {}

    @Schema(description = "점수 구간별 소개 결과")
    public record ScoreResponse(
            @Schema(description = "구간의 가장 낮은 점수", example = "80") int from,
            @Schema(description = "구간의 가장 높은 점수", example = "89") int to,
            @Schema(description = "소개한 수", example = "40") long recommendations,
            @Schema(description = "그중 친구 요청을 보낸 수", example = "12") long requests,
            @Schema(description = "그중 친구가 된 수", example = "6") long friends
    ) {}

    @Schema(name = "MatchingWeightStatisticsResponse", description = "점수 비율별 소개 결과")
    public record WeightResponse(
            @Schema(description = "점수 비율") MatchingWeightDto.WeightResponse weight,
            @Schema(description = "이 비율로 소개한 수", example = "120") long recommendations,
            @Schema(description = "그중 프로필을 본 수", example = "80") long viewed,
            @Schema(description = "그중 친구 요청을 보낸 수", example = "30") long requests,
            @Schema(description = "그중 친구가 된 수", example = "12") long friends,
            @Schema(description = "프로필 열람률 (%)", example = "66.7") Double viewRate,
            @Schema(description = "요청률 (%)", example = "25.0") Double requestRate,
            @Schema(description = "친구가 된 비율 (%)", example = "10.0") Double friendRate
    ) {}

    @Schema(description = "하루 매칭 수")
    public record DailyResponse(
            @Schema(description = "날짜 (한국 시간)", example = "2026-12-25") LocalDate date,
            @Schema(description = "소개한 수", example = "30") long recommendations,
            @Schema(description = "친구 요청을 보낸 수", example = "8") long requests,
            @Schema(description = "친구가 된 수. 요청을 보낸 날이 아니라 수락한 날로 센다", example = "3") long friends
    ) {}
}
