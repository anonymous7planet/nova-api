package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.dto.v1.MatchingStatisticsDto;
import com.nova.anonymousplanet.member.service.MatchingStatisticsService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminMatchingStatisticsController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 매칭 통계 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 매칭 통계", description = "소개와 친구 요청의 숫자. 분석가를 포함한 모든 관리자가 볼 수 있다")
@RestController
@RequestMapping("/v1/admin/statistics/matching")
@RequiredArgsConstructor
public class AdminMatchingStatisticsController {

    private final MatchingStatisticsService matchingStatisticsService;

    @Operation(summary = "매칭 현황 조회",
            description = "기간 안의 소개 수, 친구 요청 수와 결과, 비율, 점수 구간별 수. 하루는 한국 시간 0시부터이고 탈퇴한 회원의 기록도 센다.")
    @AdminActivity(code = "MATCHING_STATISTICS_VIEW", name = "매칭 통계 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<MatchingStatisticsDto.SummaryResponse>> getSummary(
            @ParameterObject @ModelAttribute @Valid MatchingStatisticsDto.PeriodRequest request) {
        return ResponseEntity.ok(NovaResponse.success(request.service() == null ? matchingStatisticsService.getSummary(Integer.parseInt(request.days()))
                : matchingStatisticsService.getSummary(Integer.parseInt(request.days()), ServiceModeCode.valueOf(request.service()))));
    }

    @Operation(summary = "일별 매칭 추이 조회",
            description = "오늘까지의 날짜별 소개·친구 요청·친구가 된 수를 오래된 날부터 돌려준다. 기록이 없는 날은 0이다.")
    @AdminActivity(code = "MATCHING_DAILY_STATISTICS_VIEW", name = "일별 매칭 추이 조회")
    @GetMapping("/daily")
    public ResponseEntity<NovaResponse<List<MatchingStatisticsDto.DailyResponse>>> getDaily(
            @ParameterObject @ModelAttribute @Valid MatchingStatisticsDto.PeriodRequest request) {
        return ResponseEntity.ok(NovaResponse.success(request.service() == null ? matchingStatisticsService.getDaily(Integer.parseInt(request.days()))
                : matchingStatisticsService.getDaily(Integer.parseInt(request.days()), ServiceModeCode.valueOf(request.service()))));
    }

    @Operation(summary = "점수 비율별 매칭 결과 조회",
            description = "기간 안의 소개를 점수 비율마다 나눠 센다. 최근 비율부터이고, 기간 안에 쓰지 않은 비율은 나오지 않는다. 소개 점수 비율을 바꾸기 전과 후를 비교할 때 쓴다.")
    @AdminActivity(code = "MATCHING_WEIGHT_STATISTICS_VIEW", name = "점수 비율별 매칭 결과 조회")
    @GetMapping("/weights")
    public ResponseEntity<NovaResponse<List<MatchingStatisticsDto.WeightResponse>>> getByWeight(
            @ParameterObject @ModelAttribute @Valid MatchingStatisticsDto.PeriodRequest request) {
        return ResponseEntity.ok(NovaResponse.success(request.service() == null ? matchingStatisticsService.getByWeight(Integer.parseInt(request.days()))
                : matchingStatisticsService.getByWeight(Integer.parseInt(request.days()), ServiceModeCode.valueOf(request.service()))));
    }
}
