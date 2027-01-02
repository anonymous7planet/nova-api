package com.nova.anonymousplanet.member.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : MemberStatisticsDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 통계 응답. 회원 개인을 알 수 있는 값은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record MemberStatisticsDto() {

    @Schema(description = "날짜별 가입자 수 조건")
    public record SignupsRequest(
            @Schema(description = "기간 (7, 30, 90일 중 하나)", example = "30", defaultValue = "30")
            @Pattern(regexp = "7|30|90", message = "{violation.statisticsDays.choice}")
            String days
    ) {
        public SignupsRequest {
            days = days == null || days.isEmpty() ? "30" : days;
        }
    }

    @Schema(description = "회원 현황. 일반 회원만 세고, 가입자 수가 아닌 숫자는 탈퇴한 회원을 뺀다. 분석가에게는 5명보다 적은 수가 null 이다 (화면에는 \"5명 미만\")")
    public record MembersResponse(
            @Schema(description = "오늘(한국 시간 0시부터) 가입한 회원 수. 가입하고 탈퇴한 사람도 포함", example = "7") Long todaySignups,
            @Schema(description = "어제(한국 시간) 가입한 회원 수. 가입하고 탈퇴한 사람도 포함", example = "5") Long yesterdaySignups,
            @Schema(description = "전체 회원 수 (탈퇴 제외, 정지 포함)", example = "73") Long totalMembers,
            @Schema(description = "정지 회원 수", example = "1") Long suspendedMembers,
            @Schema(description = "최근 7일 안에 로그인한 회원 수. 자동 로그인(토큰 재발급)은 세지 않는다", example = "40") Long recentLoginMembers,
            @Schema(description = "성별 회원 수. code는 성별 코드 (M, F, O)") List<CountResponse> genders,
            @Schema(description = "만 나이 연령대별 회원 수. code는 UNDER_20, 20S, 30S, 40S, 50S, OVER_60") List<CountResponse> ageGroups,
            @Schema(description = "이용 서비스별 회원 수. code는 NONE(가입 승인 전), DATE(소개팅), MATCH_PENDING, MATCH(맞선). 소개팅/맞선을 켜지 않은 회원은 세지 않는다") List<CountResponse> serviceModes
    ) {}

    @Schema(description = "항목별 회원 수. 회원이 없는 항목도 0으로 넣는다. 값을 정하지 않은 회원이 있을 때만 끝에 UNKNOWN을 붙인다")
    public record CountResponse(
            @Schema(description = "항목 코드", example = "M") String code,
            @Schema(description = "회원 수", example = "32") Long count
    ) {}

    @Schema(description = "하루 가입자 수")
    public record DailySignupResponse(
            @Schema(description = "날짜 (한국 시간)", example = "2026-12-24") LocalDate date,
            @Schema(description = "가입자 수. 가입하고 탈퇴한 사람도 포함", example = "7") Long count
    ) {}
}
