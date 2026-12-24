package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminPasswordResetController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 비밀번호 초기화 API. 최고관리자(SYSTEM)만 쓸 수 있다 (UserAuthService 가 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 관리자 계정")
@RestController
@RequestMapping("/v1/admin/accounts/{loginId}/password")
@RequiredArgsConstructor
public class AdminPasswordResetController {

    private final UserAuthService userAuthService;

    @Operation(summary = "관리자 비밀번호 초기화",
            description = "최고관리자가 다른 관리자의 비밀번호를 새 초기 비밀번호로 바꾼다 (다른 권한과 본인 계정은 403). 초기 비밀번호는 이 응답에서만 한 번 보여 준다. "
                    + "그 관리자는 모든 기기에서 로그아웃되고 로그인 잠금이 풀리며, 다음 로그인 때 비밀번호를 바꿔야 한다. 없는 아이디면 404(AUTH-404-01).")
    @AdminActivity(code = "ADMIN_PASSWORD_RESET", name = "관리자 비밀번호 초기화")
    @PostMapping("/reset")
    public ResponseEntity<NovaResponse<AdminAccountDto.PasswordResetResponse>> reset(
            @Parameter(description = "비밀번호를 초기화할 관리자 아이디", example = "planet02")
            @PathVariable @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}") String loginId) {
        AdminAccountDto.PasswordResetResponse response = userAuthService.resetAdminPassword(UserContext.getUserInfo(), loginId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(NovaResponse.success(response)); // 비밀번호가 브라우저에 저장되지 않게
    }
}
