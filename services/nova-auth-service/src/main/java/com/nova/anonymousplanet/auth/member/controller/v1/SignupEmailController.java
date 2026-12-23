package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SignupEmailDto;
import com.nova.anonymousplanet.auth.member.service.SignupEmailService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import io.swagger.v3.oas.annotations.Operation;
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
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : SignupEmailController
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 가입 이메일 인증 API. 로그인 없이 호출한다 (게이트웨이 설정 nova.security.free-paths 에 등록)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "가입 이메일 인증", description = "가입하기 전에 본인 이메일인지 인증번호로 확인한다. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/signup/email")
@RequiredArgsConstructor
public class SignupEmailController {

    private final SignupEmailService signupEmailService;

    @Operation(summary = "가입 인증번호 요청",
            description = "가입할 이메일로 숫자 6자리 인증번호를 보낸다 (5분 유효). 이미 가입한 이메일이면 메일을 보내지 않고 409(AUTH-409-01), "
                    + "탈퇴 후 재가입할 수 없는 이메일이면 403(AUTH-403-01), 가입 자리가 없으면 409(AUTH-409-05·06). 60초 안에 다시 요청하거나 하루 5번을 넘으면 429(AUTH-429-01).")
    @PostMapping("/code")
    public ResponseEntity<NovaResponse<Void>> requestCode(@RequestBody @Valid NovaRequest<SignupEmailDto.CodeRequest> request) {
        signupEmailService.requestCode(request.body().email());
        return ResponseEntity.ok(NovaResponse.success("인증번호를 보냈습니다."));
    }

    @Operation(summary = "가입 인증번호 확인",
            description = "인증번호가 맞으면 확인증(emailVerificationToken)을 준다 (1시간 유효). 가입 요청에 넣어 보낸다. "
                    + "번호가 틀리면 400(AUTH-400-04), 만료됐거나 5번 넘게 입력했으면 400(AUTH-400-05).")
    @PostMapping("/verify")
    public ResponseEntity<NovaResponse<SignupEmailDto.VerifyResponse>> verify(@RequestBody @Valid NovaRequest<SignupEmailDto.VerifyRequest> request) {
        String ticket = signupEmailService.verify(request.body().email(), request.body().code());
        return ResponseEntity.ok(NovaResponse.success(new SignupEmailDto.VerifyResponse(ticket), "이메일 인증 성공"));
    }
}
