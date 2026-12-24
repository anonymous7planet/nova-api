package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.util.RegexUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : AdminAccountDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 계정 추가 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public final class AdminAccountDto {

    private AdminAccountDto() {
    }

    @Schema(description = "관리자 계정 추가 요청")
    public record CreateRequest(
            @Pattern(regexp = RegexUtils.ADMIN_ID_REGEX, message = "{violation.loginId.format}")
            @Schema(description = "관리자 아이디 (영문으로 시작, 영문·숫자 4~20자). 보내지 않으면 서버가 만든다", example = "planet02")
            String loginId,

            @NotBlank(message = "{violation.name.required}")
            @Size(max = 30, message = "{violation.name.size}")
            @Schema(description = "이름", example = "김매니저", requiredMode = Schema.RequiredMode.REQUIRED)
            String name,

            @NotNull(message = "{violation.adminRole.required}")
            @Schema(description = "권한 코드 (ROLE_ADMIN: 관리자를 추가할 수 있음, ROLE_MANAGER: 추가할 수 없음)", example = "ROLE_MANAGER", requiredMode = Schema.RequiredMode.REQUIRED)
            UserRoleCode role
    ) {
        @AssertTrue(message = "{violation.adminRole.invalid}")
        @Schema(hidden = true)
        public boolean isAdminRole() {
            return role == null || role == UserRoleCode.ADMIN || role == UserRoleCode.MANAGER;
        }
    }

    @Schema(description = "관리자 계정 추가 응답. 초기 비밀번호는 이 응답에서만 볼 수 있다")
    public record CreateResponse(
            @Schema(description = "관리자 UUID", example = "7f1c2f0e-6c1b-4f0e-9a51-2d6c1f0b8a11")
            String userUuid,
            @Schema(description = "관리자 아이디 (소문자)", example = "planet02")
            String loginId,
            @Schema(description = "이름", example = "김매니저")
            String name,
            @Schema(description = "권한 코드", example = "ROLE_MANAGER")
            UserRoleCode role,
            @Schema(description = "자동으로 만든 초기 비밀번호. 다시 조회할 수 없다", example = "Example1!pass")
            String initialPassword
    ) {
        /** 비밀번호가 로그에 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "CreateResponse[userUuid=" + userUuid + ", loginId=" + loginId + ", role=" + role + ", initialPassword=****]";
        }
    }

    @Schema(description = "관리자 비밀번호 초기화 응답. 초기 비밀번호는 이 응답에서만 볼 수 있다")
    public record PasswordResetResponse(
            @Schema(description = "관리자 아이디", example = "planet02")
            String loginId,
            @Schema(description = "자동으로 만든 초기 비밀번호. 다시 조회할 수 없다", example = "Example1!pass")
            String initialPassword
    ) {
        /** 비밀번호가 로그에 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "PasswordResetResponse[loginId=" + loginId + ", initialPassword=****]";
        }
    }

    @Schema(description = "관리자 목록의 한 줄")
    public record AccountResponse(
            @Schema(description = "관리자 UUID", example = "7f1c2f0e-6c1b-4f0e-9a51-2d6c1f0b8a11")
            String userUuid,
            @Schema(description = "관리자 아이디. 아이디를 아직 붙이지 않은 예전 관리자는 null", example = "planet02")
            String loginId,
            @Schema(description = "이름", example = "김매니저")
            String name,
            @Schema(description = "권한 코드", example = "ROLE_MANAGER")
            UserRoleCode role,
            @Schema(description = "상태 코드 (NORMAL: 사용 중, SUSPENDED: 사용 중지)", example = "NORMAL")
            UserStatusCode status,
            @Schema(description = "초기 비밀번호를 아직 바꾸지 않았는지", example = "false")
            boolean passwordChangeRequired,
            @Schema(description = "마지막 로그인 일시. 로그인한 적이 없으면 null", example = "2026-12-24T10:00:00")
            LocalDateTime lastLoginAt,
            @Schema(description = "만든 일시", example = "2026-12-24T09:00:00")
            LocalDateTime createdAt
    ) {
    }
}
