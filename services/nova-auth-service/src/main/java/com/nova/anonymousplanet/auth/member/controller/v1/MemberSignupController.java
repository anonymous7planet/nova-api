package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.service.MemberSignupService;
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
 * fileName : MemberSignupController
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 예시 회원가입 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "회원가입 (예시)", description = "예시 도메인의 회원가입. 계정 정보와 예시 프로필을 함께 받는다")
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class MemberSignupController {

    private final MemberSignupService memberSignupService;

    /**
     * 회원가입
     */
    @Operation(summary = "회원가입",
            description = "계정과 예시 프로필을 만든다. 이용약관·개인정보 수집 동의는 Y여야 한다. 같은 이메일이나 본인인증 값(CI)이 있으면 409. 인증 없이 호출한다.")
    @PostMapping("/signup")
    public ResponseEntity<NovaResponse<Void>> signup(@RequestBody @Valid NovaRequest<MemberSignupDto.SignupRequest> request) {
        memberSignupService.signup(request.body());
        return ResponseEntity.ok(NovaResponse.success("회원 가입 성공"));
    }
}
