package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : ReviewStatisticsDto
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 친구찾기·심사 통계의 응답. 5명보다 적은 수는 null 이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public record ReviewStatisticsDto() {

    @Schema(name = "FriendStatisticsResponse", description = "친구찾기 통계. 5명보다 적은 수는 null (화면에는 \"5명 미만\")")
    public record FriendResponse(
            @Schema(description = "최근 30일 안에 접속한 친구찾기 회원") Long activeMembers,
            @Schema(description = "성별 (M, F, O)") List<Count> genders,
            @Schema(description = "만 나이 연령대 (UNDER_20, 20S, 30S, 40S, 50S, OVER_60)") List<Count> ageGroups,
            @Schema(description = "30일 미접속으로 끝난 회원") Long inactiveEnded
    ) {}

    @Schema(name = "StatisticsCount")
    public record Count(String code, Long count) {}

    @Schema(name = "ReviewStageStatistics", description = "승인 단계 하나의 기간 통계. 결정이 5건보다 적으면 비율·시간도 null")
    public record StageResponse(
            @Schema(description = "단계") ApplicationStageCode stage,
            @Schema(description = "승인") Long approved,
            @Schema(description = "반려") Long rejected,
            @Schema(description = "승인율 (%)", example = "80.0") Double approvalRate,
            @Schema(description = "신청부터 결정까지 평균 시간 (시간)", example = "10.5") Double averageHours,
            @Schema(description = "반려 사유 분류별 수") List<Count> rejectCategories,
            @Schema(description = "지금 심사를 기다리는 수") Long waiting,
            @Schema(description = "목표 시간을 넘긴 수") Long overdue
    ) {}
}
