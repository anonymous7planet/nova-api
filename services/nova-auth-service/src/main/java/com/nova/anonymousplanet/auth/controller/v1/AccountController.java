package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1
 * fileName : AccountController
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 계정 API: 비밀번호 변경, 선택 약관 동의 변경. 모두 로그인이 필요하다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 계정", description = "비밀번호 변경, 선택 약관 동의 변경, 탈퇴. 모두 로그인이 필요하다")
@Validated
@RestController
@RequestMapping("/v1/members/me")
@RequiredArgsConstructor
public class AccountController {

    private final UserAuthService userAuthService;

    @Operation(summary = "비밀번호 변경",
            description = "지금 비밀번호를 확인하고 새 비밀번호로 바꾼다. 지금 비밀번호가 틀리면 400(AUTH-400-06)이고 로그인 실패 횟수에 들어간다 (5번이면 423). "
                    + "새 비밀번호가 지금과 같으면 400(AUTH-400-07). 바꾸면 다른 기기는 모두 로그아웃되고, 이 기기는 응답의 새 토큰으로 로그인을 이어 간다.")
    @AdminActivity(code = "PASSWORD_CHANGE", name = "본인 비밀번호 변경")
    @PutMapping("/password")
    public ResponseEntity<NovaResponse<UserAuthDto.LoginResponse>> changePassword(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "기기 ID. 이 기기에 새 토큰을 발급한다 (최대 128자)", example = "device-1234")
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<AccountDto.PasswordChangeRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userAuthService.changePassword(userId, request.body(), deviceId.trim()), "비밀번호 변경 성공"));
    }

    @Operation(summary = "탈퇴",
            description = "비밀번호를 다시 확인하고 상태를 탈퇴(WITHDRAWN)로 바꾸며, 모든 기기가 로그아웃된다. "
                    + "개인정보는 설정 nova.auth.withdrawal.purge-after 가 지나면 지운다. "
                    + "비밀번호가 틀리면 400(AUTH-400-06)이고 로그인 실패 횟수에 들어간다. 탈퇴 뒤 로그인하면 410(AUTH-410-01), "
                    + "같은 이메일·휴대폰·CI로 가입하면 403(AUTH-403-01)이다 (재가입 허용 기간은 설정 nova.auth.withdrawal.rejoin-after).")
    @AdminActivity(code = "ADMIN_WITHDRAW", name = "관리자 본인 탈퇴")
    @PostMapping("/withdraw")
    public ResponseEntity<NovaResponse<Void>> withdraw(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<AccountDto.WithdrawRequest> request) {
        userAuthService.withdraw(userId, request.body());
        return ResponseEntity.ok(NovaResponse.success("탈퇴 완료"));
    }

    @Operation(summary = "선택 약관 동의 변경", description = "위치기반 서비스·마케팅 활용 동의를 바꾼다. 필수 약관(이용약관·개인정보 수집)은 철회할 수 없다.")
    @PutMapping("/agreements")
    public ResponseEntity<NovaResponse<AccountDto.AgreementsResponse>> updateAgreements(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<AccountDto.AgreementsUpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userAuthService.updateAgreements(userId, request.body())));
    }
}
