package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.member.dto.v1.MemberStatisticsDto;
import com.nova.anonymousplanet.member.service.MemberStatisticsService;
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
 * fileName : AdminMemberStatisticsController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 통계 조회 API. 분석가를 포함한 모든 관리자가 볼 수 있다 (NovaAdminAccessInterceptor 가 통계 주소의 조회만 분석가에게 연다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 통계", description = "대시보드에 보여 줄 회원 숫자. 분석가를 포함한 모든 관리자가 볼 수 있다. 분석가에게는 5명보다 적은 수를 null 로 준다")
@RestController
@RequestMapping("/v1/admin/statistics")
@RequiredArgsConstructor
public class AdminMemberStatisticsController {

    private final MemberStatisticsService memberStatisticsService;

    @Operation(summary = "회원 현황 조회",
            description = "오늘·어제 가입자 수, 전체·정지·최근 로그인 회원 수와 성별·연령대·이용 모드별 회원 수. 일반 회원만 세고 하루는 한국 시간 0시부터다.")
    @AdminActivity(code = "MEMBER_STATISTICS_VIEW", name = "회원 통계 조회")
    @GetMapping("/members")
    public ResponseEntity<NovaResponse<MemberStatisticsDto.MembersResponse>> getMembers() {
        return ResponseEntity.ok(NovaResponse.success(memberStatisticsService.getMembers(UserContext.getUserInfo().userRole())));
    }

    @Operation(summary = "일별 가입 추이 조회",
            description = "오늘까지의 날짜별 가입자 수를 오래된 날부터 돌려준다. 가입자가 없는 날은 0이다. 가입하고 탈퇴한 사람도 센다.")
    @AdminActivity(code = "SIGNUP_STATISTICS_VIEW", name = "일별 가입 추이 조회")
    @GetMapping("/signups")
    public ResponseEntity<NovaResponse<List<MemberStatisticsDto.DailySignupResponse>>> getDailySignups(
            @ParameterObject @ModelAttribute @Valid MemberStatisticsDto.SignupsRequest request) {
        return ResponseEntity.ok(NovaResponse.success(memberStatisticsService.getDailySignups(Integer.parseInt(request.days()), UserContext.getUserInfo().userRole())));
    }
}
