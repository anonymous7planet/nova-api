package com.nova.anonymousplanet.auth.dto.v1;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nova.anonymousplanet.core.validation.Password;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : PasswordResetDto
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 비밀번호 찾기 요청: 인증번호 요청, 새 비밀번호 저장
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public record PasswordResetDto() {

    @Schema(description = "비밀번호 찾기 인증번호 요청")
    public record CodeRequest(
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Size(max = 254, message = "{violation.email.size}")
            @Schema(description = "가입한 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            String email
    ) {}

    @Schema(description = "새 비밀번호 저장 요청")
    public record ResetRequest(
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Size(max = 254, message = "{violation.email.size}")
            @Schema(description = "인증번호를 받은 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            String email,

            @NotBlank(message = "{violation.verificationCode.required}")
            @Pattern(regexp = "[0-9]{6}", message = "{violation.verificationCode.format}")
            @Schema(description = "메일로 받은 인증번호 (숫자 6자리)", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
            String code,

            @NotBlank(message = "{violation.password.required}")
            @Password
            @Schema(description = "새 비밀번호. 8~25자, 영문 대소문자·숫자·특수문자를 각각 포함. 예전 비밀번호와 같으면 안 된다", example = "NewPassword1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String newPassword,

            @NotBlank(message = "{violation.passwordConfirm.required}")
            @Schema(description = "새 비밀번호 확인. newPassword와 같아야 한다", example = "NewPassword1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String newPasswordConfirm
    ) {
        /** 새 비밀번호와 확인 값이 같은지 검사한다. 둘 중 하나가 비면 @NotBlank 가 알려 주므로 통과시킨다 */
        @JsonIgnore
        @AssertTrue(message = "{violation.passwordConfirm.mismatch}")
        public boolean isPasswordMatch() {
            if (newPassword == null || newPassword.isBlank() || newPasswordConfirm == null || newPasswordConfirm.isBlank()) {
                return true;
            }
            return newPassword.equals(newPasswordConfirm);
        }
    }
}
