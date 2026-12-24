package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.auth.member.service.AdminMemberService;
import com.nova.anonymousplanet.auth.member.service.UserSanctionService;
import com.nova.anonymousplanet.auth.service.UserSuspensionService;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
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
    private final UserSuspensionService userSuspensionService;
    private final UserSanctionService userSanctionService;

    @Operation(summary = "회원 목록 조회",
            description = "최근 가입 순. 조건은 모두 선택이고 함께 쓰면 모두 맞는 회원만 나온다. 이메일·휴대폰으로는 회원 찾기(/search)를 쓴다.")
    @AdminActivity(code = "MEMBER_LIST", name = "회원 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<AdminMemberDto.MemberSummary>>> getMembers(
            @Parameter(description = "닉네임 (일부만 입력해도 된다)", example = "별빛")
            @RequestParam(required = false) @Size(max = 20, message = "{violation.nicknameKeyword.size}") String nickname,
            @Parameter(description = "상태 코드 (PENDING, NORMAL, SUSPENDED, WITHDRAWN)", example = "NORMAL")
            @RequestParam(required = false) UserStatusCode status,
            @Parameter(description = "성별 코드", example = "M")
            @RequestParam(required = false) GenderCode gender,
            @Parameter(description = "이용 모드 코드", example = "FRIEND")
            @RequestParam(required = false) ServiceModeCode serviceMode,
            @Parameter(description = "가입일 시작 (포함)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedFrom,
            @Parameter(description = "가입일 끝 (포함)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedTo,
            @Parameter(description = "페이지 번호 (0부터)", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{violation.page.min}") int page,
            @Parameter(description = "한 페이지의 회원 수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}") int size) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getMembers(
                new AdminMemberDto.SearchQuery(nickname, status, gender, serviceMode, joinedFrom, joinedTo), page, size)));
    }

    @Operation(summary = "이메일·휴대폰으로 회원 찾기",
            description = "전체가 정확히 같은 회원만 찾는다. 없으면 빈 목록이다. 개인정보가 주소와 접속 로그에 남지 않도록 본문으로 받는다.")
    @AdminActivity(code = "MEMBER_SEARCH", name = "이메일·휴대폰으로 회원 찾기")
    @PostMapping("/search")
    public ResponseEntity<NovaResponse<List<AdminMemberDto.MemberSummary>>> search(
            @RequestBody @Valid NovaRequest<AdminMemberDto.ContactSearchRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.findByContact(request.body().contact())));
    }

    @Operation(summary = "회원 상세 조회", description = "실명·이메일·휴대폰은 가려서 돌려준다. 없는 회원이면 404(AUTH-404-01).")
    @AdminActivity(code = "MEMBER_VIEW", name = "회원 상세 조회")
    @GetMapping("/{userUuid}")
    public ResponseEntity<NovaResponse<AdminMemberDto.MemberDetail>> getMember(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminMemberService.getMember(userUuid)));
    }

    @Operation(summary = "회원 정지",
            description = "로그인을 막고 모든 기기에서 바로 로그아웃시킨다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403). 없거나 탈퇴한 회원이면 404(AUTH-404-01).")
    @AdminActivity(code = "MEMBER_SUSPEND", name = "회원 정지")
    @PostMapping("/{userUuid}/suspend")
    public ResponseEntity<NovaResponse<Void>> suspend(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<AdminMemberDto.SuspendRequest> request) {
        userSuspensionService.suspend(UserContext.getUserInfo(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "회원 정지 해제",
            description = "쓰던 비밀번호로 다시 로그인할 수 있다. 정지 중이 아니면 아무것도 바뀌지 않는다. 영구 정지한 회원은 최고관리자만 풀 수 있다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403).")
    @AdminActivity(code = "MEMBER_RESUME", name = "회원 정지 해제")
    @PostMapping("/{userUuid}/resume")
    public ResponseEntity<NovaResponse<Void>> resume(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        userSanctionService.checkResumable(UserContext.getUserInfo(), userUuid);
        userSuspensionService.resume(UserContext.getUserInfo(), userUuid);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
