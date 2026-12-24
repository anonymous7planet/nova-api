package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountController
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 관리자 본인 계정 API (관리자 화면용). /v1/admin/** 라서 관리자 권한이 필요하다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 내 계정", description = "관리자 본인 탈퇴. 관리자 권한이 필요하다")
@RestController
@RequestMapping("/v1/admin/me")
@RequiredArgsConstructor
public class AdminAccountController {

    private final UserAuthService userAuthService;

    @Operation(summary = "관리자 탈퇴",
            description = "비밀번호를 다시 확인하고 관리자 본인 계정을 탈퇴한다 (데이터는 남기고 상태만 탈퇴, 모든 기기 로그아웃). "
                    + "비밀번호가 틀리면 400(AUTH-400-06). 마지막 남은 최고관리자면 409(AUTH-409-04).")
    @AdminActivity(code = "ADMIN_WITHDRAW", name = "관리자 본인 탈퇴")
    @PostMapping("/withdraw")
    public ResponseEntity<NovaResponse<Void>> withdraw(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<AccountDto.WithdrawRequest> request) {
        userAuthService.withdraw(userId, request.body());
        return ResponseEntity.ok(NovaResponse.success("탈퇴 완료"));
    }
}
