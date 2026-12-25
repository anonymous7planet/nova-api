package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.auth.member.service.SignupApprovalService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSignupApprovalController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인 관리 API (조회·승인·반려는 매니저 이상, 켜기·끄기는 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 가입 승인", description = "가입 승인제를 켜고 끄고, 기다리는 회원을 승인하거나 반려한다. 관리자 권한이 필요하다")
@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminSignupApprovalController {

    private final SignupApprovalService signupApprovalService;

    @Operation(summary = "가입 승인제 설정 조회", description = "매니저 이상.")
    @AdminActivity(code = "SIGNUP_APPROVAL_SETTING_VIEW", name = "가입 승인제 설정 조회")
    @GetMapping("/signup-approval")
    public ResponseEntity<NovaResponse<SignupApprovalDto.SettingResponse>> getSetting() {
        return ResponseEntity.ok(NovaResponse.success(new SignupApprovalDto.SettingResponse(signupApprovalService.isRequired())));
    }

    @Operation(summary = "가입 승인제 켜기·끄기",
            description = "앞으로 가입할 회원에게만 적용한다. 꺼도 이미 기다리는 회원은 승인·반려해야 한다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403).")
    @AdminActivity(code = "SIGNUP_APPROVAL_SETTING_CHANGE", name = "가입 승인제 설정 변경")
    @PutMapping("/signup-approval")
    public ResponseEntity<NovaResponse<SignupApprovalDto.SettingResponse>> changeSetting(@RequestBody @Valid NovaRequest<SignupApprovalDto.SettingRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.changeSetting(UserContext.getUserInfo(), request.body().required())));
    }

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
            description = "사유가 회원에게 그대로 보인다. 회원은 고쳐서 다시 신청할 수 있다. 이미 반려한 회원이면 사유를 새로 적는다. "
                    + "기다리는 회원이 아니면 409(AUTH-409-15), 없거나 탈퇴한 회원이면 404(AUTH-404-01). 매니저 이상.")
    @AdminActivity(code = "MEMBER_REJECT", name = "가입 반려")
    @PostMapping("/members/{userUuid}/reject")
    public ResponseEntity<NovaResponse<Void>> reject(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.RejectRequest> request) {
        signupApprovalService.reject(UserContext.getUserInfo(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }
}
