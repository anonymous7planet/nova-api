package com.nova.anonymousplanet.auth.signup.controller.v1;

import com.nova.anonymousplanet.auth.signup.dto.v1.SignupApprovalSettingDto;
import com.nova.anonymousplanet.auth.signup.service.SignupLimitService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.signup.controller.v1
 * fileName : AdminSignupApprovalSettingController
 * author : Jinhong Min
 * date : 2026-12-29
 * description : 가입 승인제 켜기·끄기 API (조회는 매니저 이상, 변경은 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-29      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 가입 승인", description = "가입 승인제를 켜고 끄고, 기다리는 회원을 승인하거나 반려한다. 관리자 권한이 필요하다")
@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminSignupApprovalSettingController {

    private final SignupLimitService signupLimitService;

    @Operation(summary = "가입 승인제 설정 조회", description = "매니저 이상.")
    @AdminActivity(code = "SIGNUP_APPROVAL_SETTING_VIEW", name = "가입 승인제 설정 조회")
    @GetMapping("/signup-approval")
    public ResponseEntity<NovaResponse<SignupApprovalSettingDto.SettingResponse>> getSetting() {
        return ResponseEntity.ok(NovaResponse.success(new SignupApprovalSettingDto.SettingResponse(signupLimitService.isApprovalRequired())));
    }

    @Operation(summary = "가입 승인제 켜기·끄기",
            description = "앞으로 가입할 회원에게만 적용한다. 꺼도 이미 기다리는 회원은 승인·반려해야 한다. 관리자 이상(SYSTEM·ADMIN)만 할 수 있다 (매니저는 403).")
    @AdminActivity(code = "SIGNUP_APPROVAL_SETTING_CHANGE", name = "가입 승인제 설정 변경")
    @PutMapping("/signup-approval")
    public ResponseEntity<NovaResponse<SignupApprovalSettingDto.SettingResponse>> changeSetting(@RequestBody @Valid NovaRequest<SignupApprovalSettingDto.SettingRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(signupLimitService.changeApprovalRequired(UserContext.getUserInfo(), request.body().required())));
    }
}
