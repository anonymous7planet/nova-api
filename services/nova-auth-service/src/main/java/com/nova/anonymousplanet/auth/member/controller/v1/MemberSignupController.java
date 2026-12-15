package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.service.MemberSignupService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 예시 회원가입 API
 */
@RestController
@RequestMapping("/v1")
@RequiredArgsConstructor
public class MemberSignupController {

    private final MemberSignupService memberSignupService;

    /**
     * 회원가입
     */
    @PostMapping("/signup")
    public ResponseEntity<NovaResponse<Void>> signup(@RequestBody @Valid NovaRequest<MemberSignupDto.SignupRequest> request) {
        memberSignupService.signup(request.body());
        return ResponseEntity.ok(NovaResponse.success("회원 가입 성공"));
    }
}
