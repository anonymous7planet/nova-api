package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SignupLimitDto;
import com.nova.anonymousplanet.auth.member.service.SignupLimitService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : SignupLimitController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 가입 가능 여부 API. 로그인 없이 호출한다 (게이트웨이 설정 nova.security.free-paths 에 등록)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "가입 가능 여부", description = "가입 화면을 열 때 자리가 있는지 확인한다. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/signup")
@RequiredArgsConstructor
public class SignupLimitController {

    private final SignupLimitService signupLimitService;

    @Operation(summary = "가입 가능 여부 조회",
            description = "성별마다 지금 가입할 수 있는지 돌려준다. 인원수는 알려 주지 않는다. 조회한 뒤 자리가 찰 수 있으므로 가입할 때 서버가 다시 검사한다.")
    @GetMapping("/availability")
    public ResponseEntity<NovaResponse<SignupLimitDto.AvailabilityResponse>> getAvailability() {
        return ResponseEntity.ok(NovaResponse.success(signupLimitService.getAvailability()));
    }
}
