package com.nova.anonymousplanet.auth.controller.v1;



import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1
 * fileName : UserAuthController
 * author : Jinhong Min
 * date : 2025-10-28
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-10-28      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      로그아웃 API 추가 (현재 기기 / 전체 기기)
 * 2026-12-14      Jinhong Min      로그인 기기 ID를 X-Device-Id 헤더로 받음
 * ==============================================
 */
@Tag(name = "인증", description = "로그인·로그아웃")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class UserAuthController {

    private final UserAuthService userAuthService;
    private final TokenService tokenService;

    /**
     * 로그인
     * - 기기 ID는 X-Device-Id 헤더로 받는다 (없으면 400). 로그인 세션을 기기별로 구분하는 값이다.
     */
    @Operation(summary = "로그인",
            description = "이메일·비밀번호로 로그인하고 access·refresh 토큰을 받는다. 기기 ID는 X-Device-Id 헤더로 보낸다 (없으면 400). 인증 없이 호출한다.")
    @PostMapping("/login")
    public ResponseEntity<NovaResponse<UserAuthDto.LoginResponse>> login(
            @Parameter(description = "기기 ID. 앱이 만들어 보관하는 값 (최대 128자)", example = "device-1234")
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<UserAuthDto.LoginRequest> request) {
        UserAuthDto.LoginResponse response = userAuthService.login(request.body(), deviceId.trim());
        return ResponseEntity.ok(NovaResponse.success(response));
    }

    /** 관리자 로그인 (관리자 권한 계정만) */
    @Operation(summary = "관리자 로그인",
            description = "관리자 화면용 로그인. 이메일이 아니라 관리자 아이디로 로그인한다. 관리자 권한(SYSTEM·ADMIN·MANAGER·ANALYST) 계정만 받는다. "
                    + "초기 비밀번호를 쓰는 중이면 403(AUTH-403-05)이며, /login/admin/password 로 바꾸면서 로그인한다. "
                    + "잠금(5번 실패 시 423)은 일반 로그인과 같다. 기기 ID는 X-Device-Id 헤더로 보낸다. 인증 없이 호출한다.")
    @AdminActivity(code = "ADMIN_LOGIN", name = "관리자 로그인")
    @PostMapping("/login/admin")
    public ResponseEntity<NovaResponse<UserAuthDto.AdminLoginResponse>> loginAdmin(
            @Parameter(description = "기기 ID. 앱이 만들어 보관하는 값 (최대 128자)", example = "admin-pc-1")
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<UserAuthDto.AdminLoginRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userAuthService.loginAdmin(request.body(), deviceId.trim())));
    }

    /** 관리자 비밀번호 변경 후 로그인 (초기 비밀번호를 받은 관리자) */
    @Operation(summary = "관리자 비밀번호 변경 후 로그인",
            description = "관리자 로그인이 403(AUTH-403-05)일 때 부른다. 초기 비밀번호를 새 비밀번호로 바꾸고 바로 로그인한다. 지금 비밀번호가 틀리면 400(AUTH-400-03), "
                    + "새 비밀번호가 지금과 같으면 400(AUTH-400-07). 잠금(5번 실패 시 423)은 관리자 로그인과 함께 센다. 인증 없이 호출한다.")
    @AdminActivity(code = "INITIAL_PASSWORD_CHANGE", name = "초기 비밀번호 변경 후 로그인")
    @PostMapping("/login/admin/password")
    public ResponseEntity<NovaResponse<UserAuthDto.AdminLoginResponse>> changeAdminPassword(
            @Parameter(description = "기기 ID. 앱이 만들어 보관하는 값 (최대 128자)", example = "admin-pc-1")
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<UserAuthDto.AdminPasswordChangeRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userAuthService.changeAdminPasswordAndLogin(request.body(), deviceId.trim())));
    }

    /**
     * 현재 기기 로그아웃
     * 인증 없이 호출할 수 있다. (access 토큰이 만료된 상태에서도 로그아웃 가능)
     * 대신 refresh 토큰으로 본인을 확인하고, 그 토큰의 기기 세션만 삭제한다.
     */
    @Operation(summary = "현재 기기 로그아웃",
            description = "요청 본문의 refresh 토큰으로 본인을 확인하고, 그 기기의 로그인 세션만 삭제한다. access 토큰이 만료돼도 호출할 수 있다.")
    @AdminActivity(code = "LOGOUT", name = "로그아웃")
    @PostMapping("/logout")
    public ResponseEntity<NovaResponse<Void>> logout(@RequestBody @Valid NovaRequest<TokenDto.LogoutRequest> request) {
        AdminActivityContext.owner(tokenService.logout(request.body()));
        return ResponseEntity.ok(NovaResponse.success());
    }

    /**
     * 전체 기기 로그아웃
     * access 토큰 인증이 필요하다. 회원 uuid는 gateway가 인증 후 전달한 사용자 정보에서만 가져온다.
     */
    @Operation(summary = "전체 기기 로그아웃",
            description = "내 계정의 모든 기기 로그인 세션을 삭제한다. access 토큰 인증이 필요하다.")
    @AdminActivity(code = "LOGOUT_ALL", name = "모든 기기 로그아웃")
    @PostMapping("/logout/all")
    public ResponseEntity<NovaResponse<Void>> logoutAll() {
        UserInfo userInfo = UserContext.getUserInfo();
        tokenService.logoutAll(userInfo != null ? userInfo.userUuid() : null);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
