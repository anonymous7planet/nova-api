package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.dto.v1.DashboardStatisticsDto;
import com.nova.anonymousplanet.member.service.DashboardStatisticsService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import com.nova.anonymousplanet.security.context.UserContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminDashboardStatisticsController
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 대시보드 통계. 분석가를 포함한 모든 관리자
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 대시보드 통계", description = "회원 종류별·승인 대기 현황. 분석가를 포함한 모든 관리자가 볼 수 있다")
@RestController
@RequestMapping("/v1/admin/statistics")
@RequiredArgsConstructor
public class AdminDashboardStatisticsController {

    private final DashboardStatisticsService dashboardStatisticsService;

    @Operation(summary = "회원 종류별 현황 조회", description = "일반회원·소개팅·맞선의 인원과 상태, 오늘 시작·그만둠·탈퇴. 분석가에게는 5명보다 적은 수를 null 로 준다.")
    @AdminActivity(code = "MEMBER_TYPE_STATISTICS_VIEW", name = "회원 종류별 현황 조회")
    @GetMapping("/member-types")
    public ResponseEntity<NovaResponse<List<DashboardStatisticsDto.MemberTypeResponse>>> getMemberTypes() {
        return ResponseEntity.ok(NovaResponse.success(dashboardStatisticsService.getMemberTypes(UserContext.getUserInfo().userRole())));
    }

    @Operation(summary = "승인 대기 현황 조회", description = "단계별 대기·목표 시간 초과와 오늘 신청·승인·반려. 분석가에게는 5명보다 적은 수를 null 로 준다.")
    @AdminActivity(code = "APPROVAL_STATISTICS_VIEW", name = "승인 대기 현황 조회")
    @GetMapping("/approvals")
    public ResponseEntity<NovaResponse<List<DashboardStatisticsDto.ApprovalResponse>>> getApprovals() {
        return ResponseEntity.ok(NovaResponse.success(dashboardStatisticsService.getApprovals(UserContext.getUserInfo().userRole())));
    }
}
