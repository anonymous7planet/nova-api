package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.service.MemberSignupService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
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
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : MemberSignupController
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 예시 회원가입 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      프로필 항목을 빼고 계정만 만듦
 * ==============================================
 */
@Tag(name = "회원가입 (예시)", description = "회원가입 1단계. 계정만 만들고, 프로필은 로그인한 뒤 따로 저장한다")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class MemberSignupController {

    private final MemberSignupService memberSignupService;
    private final UserAuthService userAuthService;

    /**
     * 회원가입
     * - 가입하면 바로 로그인 상태가 되도록 로그인과 같은 토큰을 돌려준다. 이 토큰으로 프로필을 저장하고 사진을 올린다.
     * - 가입(DB 저장)이 끝난 뒤 토큰을 발급한다. 토큰 발급이 실패해도 가입은 유지되고, 로그인 API로 다시 로그인하면 된다.
     */
    @Operation(summary = "회원가입",
            description = "계정을 만들고 로그인과 같은 토큰을 돌려준다. 그 토큰으로 프로필을 저장해야(POST /v1/members/me/profile) 회원 기능을 쓸 수 있다. "
                    + "이용약관·개인정보 수집 동의는 Y여야 한다. 같은 이메일·휴대폰·본인인증 값(CI)이 있으면 409. "
                    + "서버가 이메일 인증을 켰으면 emailVerificationToken 이 필요하다 (없거나 틀리면 400 AUTH-400-10). "
                    + "가입 정원이 찼으면 409 AUTH-409-05, 오늘 가입자 수가 찼으면 409 AUTH-409-06. "
                    + "기기 ID는 X-Device-Id 헤더로 보낸다. 인증 없이 호출한다.")
    @PostMapping("/signup")
    public ResponseEntity<NovaResponse<UserAuthDto.LoginResponse>> signup(
            @Parameter(description = "기기 ID. 앱이 만들어 보관하는 값 (최대 128자)", example = "device-1234")
            @RequestHeader("X-Device-Id") @NotBlank @Size(max = 128) String deviceId,
            @RequestBody @Valid NovaRequest<MemberSignupDto.SignupRequest> request) {
        memberSignupService.signup(request.body());
        UserAuthDto.LoginResponse response = userAuthService.loginAfterSignup(request.body().email(), deviceId.trim());
        return ResponseEntity.ok(NovaResponse.success(response, "회원 가입 성공"));
    }
}
