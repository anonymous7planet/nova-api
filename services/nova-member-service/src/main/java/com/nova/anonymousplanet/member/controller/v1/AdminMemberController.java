package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.member.service.AdminMemberService;
import com.nova.anonymousplanet.member.service.UserSanctionService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminMemberController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 관리 API. 조회는 매니저 이상, 정지·해제는 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (UserSuspensionService 가 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 관리")
@RestController
@RequestMapping("/v1/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberService adminMemberService;
    private final UserSanctionService userSanctionService;
    private final com.nova.anonymousplanet.member.service.AdminMemberActivityService adminMemberActivityService;

    @Operation(summary = "회원 활동 정보 조회",
            description = "이상형, 승인 기록, 소개·친구 횟수, 신고·제재, 문의, 설문 답(관리자 이상). 맞선 회원은 관리자 이상.")
    @AdminActivity(code = "MEMBER_ACTIVITY_VIEW", name = "회원 활동 정보 조회")
    @GetMapping("/{userUuid}/activities")
    public ResponseEntity<NovaResponse<com.nova.anonymousplanet.member.dto.v1.AdminMemberActivityDto.Response>> getActivities(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberActivityService.get(UserContext.getUserInfo(), userUuid)));
    }

    @Operation(summary = "회원 목록 조회",
            description = "정렬(sort)을 정하지 않으면 최근 가입 순이다. 조건은 모두 선택이고 함께 쓰면 모두 맞는 회원만 나온다. 이메일·휴대폰으로는 회원 찾기(/search)를 쓴다. 맞선 회원과 탈퇴 뒤 개인정보를 지운 회원은 관리자 이상에게만 나온다. 매니저가 맞선 회원만 찾으면(memberType·serviceMode가 MATCH) 403.")
    @AdminActivity(code = "MEMBER_LIST", name = "회원 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<AdminMemberDto.MemberSummary>>> getMembers(
            @ParameterObject @ModelAttribute @Valid AdminMemberDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getMembers(UserContext.getUserInfo(), request)));
    }

    @Operation(summary = "이메일·휴대폰으로 회원 찾기",
            description = "전체가 정확히 같은 회원만 찾는다. 없으면 빈 목록이다. 개인정보가 주소와 접속 로그에 남지 않도록 본문으로 받는다.")
    @AdminActivity(code = "MEMBER_SEARCH", name = "이메일·휴대폰으로 회원 찾기")
    @PostMapping("/search")
    public ResponseEntity<NovaResponse<List<AdminMemberDto.MemberSummary>>> search(
            @RequestBody @Valid NovaRequest<AdminMemberDto.ContactSearchRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.findByContact(request.body().contact())));
    }

    @Operation(summary = "회원 상세 조회", description = "실명·이메일·휴대폰은 가려서 돌려준다. 맞선 회원은 관리자 이상. 없는 회원이면 404(AUTH-404-01).")
    @AdminActivity(code = "MEMBER_VIEW", name = "회원 상세 조회")
    @GetMapping("/{userUuid}")
    public ResponseEntity<NovaResponse<AdminMemberDto.MemberDetail>> getMember(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getMember(UserContext.getUserInfo(), userUuid)));
    }

    @Operation(summary = "회원 상태 이력 조회", description = "최근 것부터. 이 기능이 생기기 전의 변경은 없다. 맞선 회원은 관리자 이상.")
    @AdminActivity(code = "MEMBER_STATUS_HISTORY", name = "회원 상태 이력 조회")
    @GetMapping("/{userUuid}/status-history")
    public ResponseEntity<NovaResponse<List<AdminMemberDto.StatusChangeResponse>>> getStatusHistory(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getStatusHistory(UserContext.getUserInfo(), userUuid)));
    }

    @Operation(summary = "회원 이름 보기", description = "가리지 않은 이름을 돌려준다. 이유를 적어야 하고 활동 기록에 남는다. 맞선 회원은 관리자 이상.")
    @AdminActivity(code = "MEMBER_NAME_VIEW", name = "회원 이름 보기")
    @PostMapping("/{userUuid}/name")
    public ResponseEntity<NovaResponse<AdminMemberDto.NameResponse>> revealName(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<AdminMemberDto.NameRequest> request) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(NovaResponse.success(adminMemberService.revealName(UserContext.getUserInfo(), userUuid)));
    }

    @Operation(summary = "회원 접속 날짜 조회", description = "로그인한 날짜를 최근 것부터 돌려준다. 이 기능 이후의 기록만 있다. 맞선 회원은 관리자 이상.")
    @AdminActivity(code = "MEMBER_ACCESS_DAYS", name = "회원 접속 날짜 조회")
    @GetMapping("/{userUuid}/access-days")
    public ResponseEntity<NovaResponse<NovaPagingResponse<AdminMemberDto.AccessDayResponse>>> getAccessDays(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @ParameterObject @ModelAttribute @Valid AdminMemberDto.AccessDayRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                adminMemberService.getAccessDays(UserContext.getUserInfo(), userUuid, request.page(), request.size())));
    }

    @Operation(summary = "회원의 하루 접속 기록 조회", description = "일시·기기·앱 버전. IP 는 관리자 이상에게만 나온다. 맞선 회원은 관리자 이상.")
    @AdminActivity(code = "MEMBER_ACCESS_LOGS", name = "회원 접속 기록 조회")
    @GetMapping("/{userUuid}/access-days/{date}")
    public ResponseEntity<NovaResponse<List<AdminMemberDto.AccessLogResponse>>> getAccessLogs(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "날짜", example = "2027-01-01") @PathVariable @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate date) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getAccessLogs(UserContext.getUserInfo(), userUuid, date)));
    }

    @Operation(summary = "회원 정지",
            description = "로그인을 막고 모든 기기에서 바로 로그아웃시킨다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403). 없거나 탈퇴한 회원이면 404(AUTH-404-01).")
    @AdminActivity(code = "MEMBER_SUSPEND", name = "회원 정지")
    @PostMapping("/{userUuid}/suspend")
    public ResponseEntity<NovaResponse<Void>> suspend(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<AdminMemberDto.SuspendRequest> request) {
        adminMemberService.suspend(UserContext.getUserInfo(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "회원 정지 해제",
            description = "쓰던 비밀번호로 다시 로그인할 수 있다. 정지 중이 아니면 아무것도 바뀌지 않는다. 영구 정지한 회원은 최고관리자만 풀 수 있다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403).")
    @AdminActivity(code = "MEMBER_RESUME", name = "회원 정지 해제")
    @PostMapping("/{userUuid}/resume")
    public ResponseEntity<NovaResponse<Void>> resume(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        userSanctionService.checkResumable(UserContext.getUserInfo(), userUuid);
        adminMemberService.resume(UserContext.getUserInfo(), userUuid);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
