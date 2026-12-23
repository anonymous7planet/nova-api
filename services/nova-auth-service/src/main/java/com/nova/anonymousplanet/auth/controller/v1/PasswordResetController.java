package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.PasswordResetDto;
import com.nova.anonymousplanet.auth.service.PasswordResetService;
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
 * packageName : com.nova.anonymousplanet.auth.controller.v1
 * fileName : PasswordResetController
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 비밀번호 찾기 API. 로그인 없이 호출한다 (게이트웨이 설정 nova.security.free-paths 에 등록)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "비밀번호 찾기", description = "이메일 인증번호로 새 비밀번호를 정한다. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/password/reset")
@RequiredArgsConstructor
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    @Operation(summary = "인증번호 요청",
            description = "가입한 이메일로 숫자 6자리 인증번호를 보낸다 (5분 유효). 가입하지 않은 이메일이어도 같은 200 응답이고 메일만 보내지 않는다. "
                    + "60초 안에 다시 요청하거나 하루 5번을 넘으면 429(AUTH-429-01). 관리자 계정에는 보내지 않는다.")
    @PostMapping("/code")
    public ResponseEntity<NovaResponse<Void>> requestCode(@RequestBody @Valid NovaRequest<PasswordResetDto.CodeRequest> request) {
        passwordResetService.requestCode(request.body());
        return ResponseEntity.ok(NovaResponse.success("가입한 이메일이면 인증번호를 보냈습니다."));
    }

    @Operation(summary = "새 비밀번호 저장",
            description = "인증번호를 확인하고 새 비밀번호로 바꾼다. 번호가 틀리면 400(AUTH-400-04), 만료됐거나 5번 넘게 입력했으면 400(AUTH-400-05), "
                    + "예전 비밀번호와 같으면 400(AUTH-400-07). 바꾸면 모든 기기가 로그아웃되고 로그인 잠금이 풀린다. 토큰은 주지 않으므로 새 비밀번호로 다시 로그인한다.")
    @PostMapping
    public ResponseEntity<NovaResponse<Void>> reset(@RequestBody @Valid NovaRequest<PasswordResetDto.ResetRequest> request) {
        passwordResetService.reset(request.body());
        return ResponseEntity.ok(NovaResponse.success("비밀번호 변경 성공"));
    }
}
