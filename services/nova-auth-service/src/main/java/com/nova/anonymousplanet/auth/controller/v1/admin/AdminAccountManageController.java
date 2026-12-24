package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.AdminAccountService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountManageController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 목록 조회, 사용 중지, 다시 사용, 권한 변경, 삭제 API. 최고관리자(SYSTEM)만 쓸 수 있다 (AdminAccountService 가 검사)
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

    @Operation(summary = "관리자 목록 조회", description = "탈퇴하지 않은 관리자를 먼저 만든 순서로 모두 돌려준다. 최고관리자만 할 수 있다 (다른 권한은 403).")
    @AdminActivity(code = "ADMIN_LIST", name = "관리자 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<List<AdminAccountDto.AccountResponse>>> getAccounts() {
        return ResponseEntity.ok(NovaResponse.success(adminAccountService.getAccounts(UserContext.getUserInfo())));
    }

    @Operation(summary = "관리자 사용 중지",
            description = "로그인을 막고 모든 기기에서 바로 로그아웃시킨다. 계정과 기록은 남는다. 최고관리자만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01).")
    @AdminActivity(code = "ADMIN_SUSPEND", name = "관리자 사용 중지")
    @PostMapping("/{loginId}/suspend")
    public ResponseEntity<NovaResponse<Void>> suspend(
            @Parameter(description = "사용을 중지할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        adminAccountService.suspend(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "관리자 다시 사용",
            description = "사용 중지를 푼다. 비밀번호는 쓰던 그대로다. 최고관리자만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01).")
    @AdminActivity(code = "ADMIN_RESUME", name = "관리자 다시 사용")
    @PostMapping("/{loginId}/resume")
    public ResponseEntity<NovaResponse<Void>> resume(
            @Parameter(description = "다시 사용할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        adminAccountService.resume(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "관리자 권한 변경",
            description = "권한이 바뀐 관리자는 모든 기기에서 바로 로그아웃된다. 최고관리자만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01). "
                    + "새 권한에 자리가 없으면 409(AUTH-409-08), 마지막 남은 최고관리자를 내리면 409(AUTH-409-04).")
    @AdminActivity(code = "ADMIN_ROLE_CHANGE", name = "관리자 권한 변경")
    @PutMapping("/{loginId}/role")
    public ResponseEntity<NovaResponse<Void>> changeRole(
            @Parameter(description = "권한을 바꿀 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId,
            @RequestBody @Valid NovaRequest<AdminAccountDto.RoleUpdateRequest> request) {
        adminAccountService.changeRole(UserContext.getUserInfo(), loginId, request.body().role());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "관리자 삭제",
            description = "모든 기기에서 바로 로그아웃되고 다시 로그인할 수 없다. 되돌릴 수 없고 같은 아이디도 다시 쓸 수 없다. "
                    + "최고관리자만 할 수 있고 본인 계정은 403, 없는 아이디면 404(AUTH-404-01). 마지막 남은 최고관리자면 409(AUTH-409-04).")
    @AdminActivity(code = "ADMIN_DELETE", name = "관리자 삭제")
    @DeleteMapping("/{loginId}")
    public ResponseEntity<NovaResponse<Void>> delete(
            @Parameter(description = "삭제할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        adminAccountService.delete(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
