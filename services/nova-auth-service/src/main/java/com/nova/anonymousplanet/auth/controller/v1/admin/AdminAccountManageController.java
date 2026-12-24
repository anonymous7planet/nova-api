package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.activity.AdminActivity;
import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.AdminAccountService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountManageController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 목록 조회, 사용 중지, 다시 사용 API. ADMIN(슈퍼관리자)만 쓸 수 있다 (AdminAccountService 가 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 관리자 계정")
@RestController
@RequestMapping("/v1/admin/accounts")
@RequiredArgsConstructor
public class AdminAccountManageController {

    private final AdminAccountService adminAccountService;

    @Operation(summary = "관리자 목록 조회", description = "탈퇴하지 않은 관리자를 먼저 만든 순서로 모두 돌려준다. ADMIN 만 할 수 있다 (MANAGER 는 403).")
    @AdminActivity(code = "ADMIN_LIST", name = "관리자 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<List<AdminAccountDto.AccountResponse>>> getAccounts() {
        return ResponseEntity.ok(NovaResponse.success(adminAccountService.getAccounts(UserContext.getUserInfo())));
    }

    @Operation(summary = "관리자 사용 중지",
            description = "로그인을 막고 모든 기기에서 바로 로그아웃시킨다. 계정과 기록은 남는다. ADMIN 만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01).")
    @AdminActivity(code = "ADMIN_SUSPEND", name = "관리자 사용 중지")
    @PostMapping("/{loginId}/suspend")
    public ResponseEntity<NovaResponse<Void>> suspend(
            @Parameter(description = "사용을 중지할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        adminAccountService.suspend(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "관리자 다시 사용",
            description = "사용 중지를 푼다. 비밀번호는 쓰던 그대로다. ADMIN 만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01).")
    @AdminActivity(code = "ADMIN_RESUME", name = "관리자 다시 사용")
    @PostMapping("/{loginId}/resume")
    public ResponseEntity<NovaResponse<Void>> resume(
            @Parameter(description = "다시 사용할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        adminAccountService.resume(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
