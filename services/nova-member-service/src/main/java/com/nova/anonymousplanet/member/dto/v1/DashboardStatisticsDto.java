package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : DashboardStatisticsDto
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 대시보드의 회원 종류별·승인 대기 현황. 개인을 알 수 있는 값은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public record DashboardStatisticsDto() {

    @Schema(description = "회원 종류 하나의 현황. 분석가에게는 5명보다 적은 수가 null 이다")
    public record MemberTypeResponse(
            @Schema(description = "GENERAL(일반회원), DATE(소개팅), MATCH(맞선)", example = "DATE") String type,
            @Schema(description = "현재 인원 (가입 승인된 회원, 정지 포함)", example = "120") Long total,
            @Schema(description = "정상", example = "100") Long normal,
            @Schema(description = "휴면 예정 (23일 이상 미접속)", example = "8") Long dormantSoon,
            @Schema(description = "휴면", example = "7") Long dormant,
            @Schema(description = "정지", example = "5") Long suspended,
            @Schema(description = "오늘 시작 (일반회원은 가입 승인)", example = "6") Long todayStarted,
            @Schema(description = "오늘 모드를 그만둠 (일반회원은 0)", example = "5") Long todayStopped,
            @Schema(description = "오늘 탈퇴", example = "5") Long todayWithdrawn
    ) {}

    @Schema(description = "승인 단계 하나의 현황. 분석가에게는 5명보다 적은 수가 null 이다")
    public record ApprovalResponse(
            @Schema(description = "단계 (SIGNUP, DATING, MATCH)", example = "SIGNUP") ApplicationStageCode stage,
            @Schema(description = "심사를 기다리는 수", example = "12") Long waiting,
            @Schema(description = "목표 시간(맞선 72시간, 나머지 24시간)을 넘긴 수", example = "5") Long overdue,
            @Schema(description = "오늘 신청", example = "9") Long todayApplied,
            @Schema(description = "오늘 승인", example = "7") Long todayApproved,
            @Schema(description = "오늘 반려", example = "5") Long todayRejected
    ) {}
}
