package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.*;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : UserAuthDto
 * author : Jinhong Min
 * date : 2025-11-04
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-04      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      로그인 이메일·비밀번호 길이 제한(@Size) 추가 (BCrypt 는 72바이트까지만 처리)
 * 2026-12-22      Jinhong Min      검증 문구를 메시지 키({violation.*})로 변경 (4개 언어)
 * ==============================================
 */
public record UserAuthDto() {

    /**
     * Login
     * @param email 아이디
     * @param password 비밀번호
     * @param deviceId 기계아이디 (선택, 예전 형식 호환용. 서버는 읽지 않고 X-Device-Id 헤더 값을 쓴다)
     */
    @Schema(description = "로그인 요청")
    public record LoginRequest(
        @Email(message = "{violation.email.format}")
        @NotBlank(message = "{violation.email.required}")
        @Schema(description = "로그인 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
        @Size(max = 254, message = "{violation.email.size}")
        String email,

        @NotBlank(message = "{violation.password.required}")
        @Schema(description = "비밀번호", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
        @Size(max = 72, message = "{violation.password.size}")
        String password,

        @Schema(hidden = true)
        String deviceId   // 지금은 쓰지 않음: 기기 ID는 X-Device-Id 헤더로 받는다 (UserAuthController)
    ) {
    }

    @Schema(description = "로그인 응답")
    public record LoginResponse(
        // 1. 사용자 식별 정보
        @Schema(description = "이메일", example = "user@example.com")
        String email,      // email
        @Schema(description = "이름", example = "홍길동")
        String name,       // 이름
        @Schema(description = "성별 코드 (M: 남성, F: 여성)", example = "M")
        GenderCode gender, // 성별
        // 2. 토큰 정보
        @Schema(description = "발급한 토큰 정보")
        TokenDto.IssueResponse tokenInfo     // Access Token 및 Refresh Token 정보 DTO
    ) {
    }
}
