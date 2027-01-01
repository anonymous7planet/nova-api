package com.nova.anonymousplanet.auth.signup.controller.v1;

import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.auth.signup.dto.v1.SignupLimitDto;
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
 * fileName : AdminSignupLimitController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 가입 인원 제한 관리 API (조회는 매니저 이상, 변경은 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 가입 인원 제한", description = "성별 정원과 하루 가입자 수를 조회하고 바꾼다. 최고관리자만 쓴다")
@RestController
@RequestMapping("/v1/admin/signup-limit")
@RequiredArgsConstructor
public class AdminSignupLimitController {

    private final SignupLimitService signupLimitService;

    @Operation(summary = "가입 인원 제한 조회", description = "정원과 하루 가입자 수, 지금 인원을 돌려준다. null은 제한 없음이다. 최고관리자만.")
    @AdminActivity(code = "SIGNUP_LIMIT_VIEW", name = "가입 인원 제한 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<SignupLimitDto.LimitResponse>> getLimit() {
        AdminPermissions.requireSuperAdmin(UserContext.getUserInfo());
        return ResponseEntity.ok(NovaResponse.success(signupLimitService.getLimit()));
    }

    @Operation(summary = "가입 인원 제한 변경",
            description = "네 항목을 통째로 바꾼다. 보내지 않거나 null인 항목은 제한이 없어지고, 0이면 가입을 받지 않는다. 바로 적용되며, "
                    + "지금 인원보다 작게 줄여도 기존 회원은 그대로이고 새 가입만 막힌다. 최고관리자(SYSTEM)만 할 수 있다.")
    @AdminActivity(code = "SIGNUP_LIMIT_CHANGE", name = "가입 인원 제한 변경")
    @PutMapping
    public ResponseEntity<NovaResponse<SignupLimitDto.LimitResponse>> updateLimit(@RequestBody @Valid NovaRequest<SignupLimitDto.UpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(signupLimitService.updateLimit(UserContext.getUserInfo(), request.body())));
    }
}
