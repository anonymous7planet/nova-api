package com.nova.anonymousplanet.auth.controller.v1;

/*
  projectName : nova-api
  packageName : com.nova.anonymousplanet.auth.controller
  fileName : UserController
  author : Jinhong Min
  date : 2025-10-28
  description : 
  ==============================================
  DATE            AUTHOR          NOTE
  ----------------------------------------------
  2025-10-28      Jinhong Min      최초 생성
  2026-12-09      Jinhong Min      로그아웃 API 추가 (현재 기기 / 전체 기기)
  2026-12-14      Jinhong Min      로그인 기기 ID를 X-Device-Id 헤더로 받음
  ==============================================
 */

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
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

@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class UserAuthController {

    private final UserAuthService userAuthService;
    private final TokenService tokenService;

    /**
     * 회원가입
     */
    @PostMapping("/signup")
    public ResponseEntity<NovaResponse<Void>> signup(@RequestBody @Valid NovaRequest<UserAuthDto.SignupRequest> request) {
        userAuthService.signup(request.body());
        return ResponseEntity.ok(NovaResponse.success("회원 가입 성공"));
    }

    /**
     * 로그인
     * - 기기 ID는 X-Device-Id 헤더로 받는다 (없으면 400). 로그인 세션을 기기별로 구분하는 값이다.
     */
    @PostMapping("/login")
    public ResponseEntity<NovaResponse<UserAuthDto.LoginResponse>> login(
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<UserAuthDto.LoginRequest> request) {
        UserAuthDto.LoginResponse response = userAuthService.login(request.body(), deviceId.trim());
        return ResponseEntity.ok(NovaResponse.success(response));
    }

    /**
     * 현재 기기 로그아웃
     * 인증 없이 호출할 수 있다. (access 토큰이 만료된 상태에서도 로그아웃 가능)
     * 대신 refresh 토큰으로 본인을 확인하고, 그 토큰의 기기 세션만 삭제한다.
     */
    @PostMapping("/logout")
    public ResponseEntity<NovaResponse<Void>> logout(@RequestBody @Valid NovaRequest<TokenDto.LogoutRequest> request) {
        tokenService.logout(request.body());
        return ResponseEntity.ok(NovaResponse.success());
    }

    /**
     * 전체 기기 로그아웃
     * access 토큰 인증이 필요하다. 회원 uuid는 gateway가 인증 후 전달한 사용자 정보에서만 가져온다.
     */
    @PostMapping("/logout/all")
    public ResponseEntity<NovaResponse<Void>> logoutAll() {
        UserInfo userInfo = UserContext.getUserInfo();
        tokenService.logoutAll(userInfo != null ? userInfo.userUuid() : null);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
