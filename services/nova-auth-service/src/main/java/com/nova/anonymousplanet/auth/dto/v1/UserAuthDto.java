package com.nova.anonymousplanet.auth.dto.v1;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.core.validation.Password;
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

    /** 관리자 로그인. 아이디는 이메일이 아니라 일반 아이디이고, 대소문자를 구분하지 않는다 */
    @Schema(description = "관리자 로그인 요청")
    public record AdminLoginRequest(
        @NotBlank(message = "{violation.loginId.required}")
        @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}")
        @Schema(description = "관리자 아이디 (영문으로 시작, 영문·숫자 4~20자, 대소문자 구분 없음)", example = "planet01", requiredMode = Schema.RequiredMode.REQUIRED)
        String loginId,

        @NotBlank(message = "{violation.password.required}")
        @Schema(description = "비밀번호", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
        @Size(max = 72, message = "{violation.password.size}")
        String password
    ) {
    }

    /** 초기 비밀번호를 새 비밀번호로 바꾸면서 로그인한다 */
    @Schema(description = "관리자 비밀번호 변경 후 로그인 요청")
    public record AdminPasswordChangeRequest(
        @NotBlank(message = "{violation.loginId.required}")
        @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}")
        @Schema(description = "관리자 아이디", example = "planet02", requiredMode = Schema.RequiredMode.REQUIRED)
        String loginId,

        @NotBlank(message = "{violation.currentPassword.required}")
        @Size(max = 72, message = "{violation.currentPassword.size}")
        @Schema(description = "지금 비밀번호 (받은 초기 비밀번호)", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
        String currentPassword,

        @NotBlank(message = "{violation.password.required}")
        @Password
        @Schema(description = "새 비밀번호. 8~25자, 영문 대소문자·숫자·특수문자를 각각 포함. 지금 비밀번호와 같으면 안 된다", example = "NewPassword1!", requiredMode = Schema.RequiredMode.REQUIRED)
        String newPassword,

        @NotBlank(message = "{violation.passwordConfirm.required}")
        @Schema(description = "새 비밀번호 확인. newPassword와 같아야 한다", example = "NewPassword1!", requiredMode = Schema.RequiredMode.REQUIRED)
        String newPasswordConfirm
    ) {
        /** 둘 중 하나가 비면 @NotBlank 가 알려 주므로 통과시킨다 */
        @JsonIgnore
        @AssertTrue(message = "{violation.passwordConfirm.mismatch}")
        public boolean isPasswordMatch() {
            if (newPassword == null || newPassword.isBlank() || newPasswordConfirm == null || newPasswordConfirm.isBlank()) {
                return true;
            }
            return newPassword.equals(newPasswordConfirm);
        }
    }

    @Schema(description = "관리자 로그인 응답")
    public record AdminLoginResponse(
        @Schema(description = "관리자 아이디", example = "planet01")
        String loginId,
        @Schema(description = "이름", example = "관리자")
        String name,
        @Schema(description = "발급한 토큰 정보")
        TokenDto.IssueResponse tokenInfo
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
