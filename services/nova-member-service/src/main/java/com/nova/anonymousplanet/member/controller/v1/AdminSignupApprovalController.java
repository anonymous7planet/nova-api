package com.nova.anonymousplanet.member.controller.v1;

import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springdoc.core.annotations.ParameterObject;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.service.SignupApprovalService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminSignupApprovalController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인·반려 API (매니저 이상). 승인제 켜기·끄기는 signup 의 AdminSignupApprovalSettingController
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 가입 승인", description = "가입을 기다리는 회원을 승인하거나 반려한다. 관리자 권한이 필요하다")
@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminSignupApprovalController {

    private final SignupApprovalService signupApprovalService;

    @Operation(summary = "가입 승인",
            description = "정상 회원이 되고 모든 기기에서 로그아웃된다 (다시 로그인하면 이용할 수 있다). 반려한 회원도 승인할 수 있다. "
                    + "기다리는 회원이 아니면 409(AUTH-409-15), 없거나 탈퇴한 회원이면 404(AUTH-404-01). 매니저 이상.")
    @AdminActivity(code = "MEMBER_APPROVE", name = "가입 승인")
    @PostMapping("/members/{userUuid}/approve")
    public ResponseEntity<NovaResponse<Void>> approve(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        signupApprovalService.approve(UserContext.getUserInfo(), userUuid);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "가입 반려",
            description = "사유가 회원에게 그대로 보인다. type 이 없으면 바로 재신청이다. 매니저가 30일·영구를 고르면 관리자에게 올라가고 회원에게는 심사 중으로 보인다. "
                    + "기다리는 회원이 아니면 409(AUTH-409-15), 없거나 탈퇴한 회원이면 404(AUTH-404-01). 매니저 이상.")
    @AdminActivity(code = "MEMBER_REJECT", name = "가입 반려")
    @PostMapping("/members/{userUuid}/reject")
    public ResponseEntity<NovaResponse<Void>> reject(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.RejectRequest> request) {
        signupApprovalService.reject(UserContext.getUserInfo(), userUuid, request.body());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "올라온 반려 결정", description = "매니저가 올린 30일·영구 반려를 결정한다. UPHOLD 가 아니면 note 가 필요하다. 관리자 이상.")
    @AdminActivity(code = "MEMBER_REJECT_DECIDE", name = "올라온 반려 결정")
    @PostMapping("/members/{userUuid}/reject/decision")
    public ResponseEntity<NovaResponse<Void>> decide(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.DecisionRequest> request) {
        signupApprovalService.decide(UserContext.getUserInfo(), userUuid, request.body());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "가입 심사 열기", description = "이전 신청 기록을 돌려준다. 처음 연 관리자만 30분 동안 처리할 수 있다 (editable). 매니저 이상.")
    @AdminActivity(code = "MEMBER_REVIEW_OPEN", name = "가입 심사 열기")
    @PostMapping("/members/{userUuid}/application/open")
    public ResponseEntity<NovaResponse<SignupApprovalDto.ReviewResponse>> review(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.review(UserContext.getUserInfo(), userUuid)));
    }

    @Operation(summary = "가입 승인 신청 목록", description = "상태별 목록과 건수. appealOnly=true 는 관리자 이상.")
    @GetMapping("/signup-applications")
    public ResponseEntity<NovaResponse<SignupApprovalDto.ListResponse>> list(
            @ParameterObject @ModelAttribute @Valid SignupApprovalDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.list(UserContext.getUserInfo(), request)));
    }

    @Operation(summary = "영구 반려 이의 처리", description = "처음 결정한 관리자는 처리할 수 없다 (최고관리자는 가능). 관리자 이상.")
    @AdminActivity(code = "MEMBER_APPEAL_DECIDE", name = "반려 이의 처리")
    @PostMapping("/members/{userUuid}/appeal")
    public ResponseEntity<NovaResponse<Void>> decideAppeal(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.AppealDecisionRequest> request) {
        signupApprovalService.decideAppeal(UserContext.getUserInfo(), userUuid, request.body().accept());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "가입 담당자 후보", description = "사용 중인 매니저 이상 계정. 최고관리자만.")
    @GetMapping("/signup-applications/assignees")
    public ResponseEntity<NovaResponse<java.util.List<SignupApprovalDto.Assignee>>> assignees() {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.assignees(UserContext.getUserInfo())));
    }

    @Operation(summary = "가입 담당자 변경", description = "처리 전 신청의 담당자를 바꾼다. 후보가 아니면 400(MEMBER-400-24), 끝난 신청이면 409. 최고관리자만.")
    @AdminActivity(code = "MEMBER_ASSIGNEE_CHANGE", name = "가입 담당자 변경")
    @PutMapping("/members/{userUuid}/application/assignee")
    public ResponseEntity<NovaResponse<Void>> changeAssignee(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.AssigneeRequest> request) {
        signupApprovalService.changeAssignee(UserContext.getUserInfo(), userUuid, request.body().loginId());
        return ResponseEntity.ok(NovaResponse.success());
    }
}
