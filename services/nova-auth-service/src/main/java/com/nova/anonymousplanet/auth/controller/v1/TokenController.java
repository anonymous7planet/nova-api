package com.nova.anonymousplanet.auth.controller.v1;

import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.service.TokenService;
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
 * fileName : TokenController
 * author : Jinhong Min
 * date : 2025-11-11
 * description : 토큰 재발급 API
 * - 앱은 로그인 응답의 accessToken·refreshToken을 저장한다.
 * - accessToken이 만료되면 refreshToken을 요청 본문에 담아 /v1/token/refresh 로 보낸다. 쿠키는 쓰지 않는다.
 * - 회원 uuid와 deviceId는 refreshToken 안에 들어 있어서 따로 보내지 않는다. deviceId는 앱이 만들어 로그인 때 X-Device-Id 헤더로 보낸다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-11      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      토큰 저장 방식 설명을 실제 동작에 맞게 수정
 * ==============================================
 */
@Tag(name = "토큰", description = "access 토큰 재발급")
@RestController
@RequestMapping("/v1/token")
@RequiredArgsConstructor
public class TokenController {

    private final TokenService tokenService;


    /**
     * 토큰 재발급
     * 요청 본문의 refresh 토큰으로 새 access·refresh 토큰을 발급한다.
     */
    @Operation(summary = "토큰 재발급",
            description = "요청 본문의 refresh 토큰으로 새 access·refresh 토큰을 발급한다. 인증 없이 호출한다.")
    @PostMapping("/refresh")
    public ResponseEntity<NovaResponse<TokenDto.ReIssueResponse>> refresh(
        @RequestBody @Valid NovaRequest<TokenDto.ReIssueRequest> request) {
        return ResponseEntity.ok(
            NovaResponse.success(tokenService.reIssue(request.body())));
    }
}