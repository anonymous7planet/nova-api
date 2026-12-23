package com.nova.anonymousplanet.auth.member.dto.v1;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : SignupEmailDto
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 가입 이메일 인증 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
public record SignupEmailDto() {

    @Schema(description = "가입 인증번호 요청")
    public record CodeRequest(
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Size(max = 254, message = "{violation.email.size}")
            @Schema(description = "가입할 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            String email
    ) {}

    @Schema(description = "가입 인증번호 확인 요청")
    public record VerifyRequest(
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Size(max = 254, message = "{violation.email.size}")
            @Schema(description = "인증번호를 받은 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            String email,

            @NotBlank(message = "{violation.verificationCode.required}")
            @Pattern(regexp = "[0-9]{6}", message = "{violation.verificationCode.format}")
            @Schema(description = "메일로 받은 인증번호 (숫자 6자리)", example = "123456", requiredMode = Schema.RequiredMode.REQUIRED)
            String code
    ) {}

    @Schema(description = "가입 인증번호 확인 응답")
    public record VerifyResponse(
            @Schema(description = "이메일 인증 확인증. 가입 요청의 emailVerificationToken 에 넣는다 (1시간 유효)", example = "q3Zk0c7m...")
            String emailVerificationToken
    ) {}
}
