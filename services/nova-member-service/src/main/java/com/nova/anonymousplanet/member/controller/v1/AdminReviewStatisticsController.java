package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto;
import com.nova.anonymousplanet.member.dto.v1.ReviewStatisticsDto;
import com.nova.anonymousplanet.member.service.ReviewStatisticsService;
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
 * fileName : AdminReviewStatisticsController
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 친구찾기·심사 통계. 분석가를 포함한 모든 관리자
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 친구찾기·심사 통계", description = "분석가를 포함한 모든 관리자가 볼 수 있다. 5명보다 적은 수는 null 이다")
@RestController
@RequestMapping("/v1/admin/statistics")
@RequiredArgsConstructor
public class AdminReviewStatisticsController {

    private final ReviewStatisticsService reviewStatisticsService;

    @Operation(summary = "친구찾기 통계 조회", description = "최근 30일 안에 접속한 친구찾기 회원의 성별·연령대와 미접속으로 끝난 회원 수.")
    @AdminActivity(code = "FRIEND_STATISTICS_VIEW", name = "친구찾기 통계 조회")
    @GetMapping("/friend")
    public ResponseEntity<NovaResponse<ReviewStatisticsDto.FriendResponse>> getFriend() {
        return ResponseEntity.ok(NovaResponse.success(reviewStatisticsService.getFriend()));
    }

    @Operation(summary = "심사 통계 조회", description = "단계별 승인율, 평균 처리 시간, 반려 사유, 밀린 건수.")
    @AdminActivity(code = "REVIEW_STATISTICS_VIEW", name = "심사 통계 조회")
    @GetMapping("/reviews")
    public ResponseEntity<NovaResponse<List<ReviewStatisticsDto.StageResponse>>> getReviews(
            @ParameterObject @ModelAttribute @Valid MemberStatisticsDto.SignupsRequest request) {
        return ResponseEntity.ok(NovaResponse.success(reviewStatisticsService.getReviews(Integer.parseInt(request.days()))));
    }
}
