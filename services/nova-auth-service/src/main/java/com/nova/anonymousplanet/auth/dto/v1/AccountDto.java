package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.validation.Password;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : AccountDto
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 계정 요청/응답: 비밀번호 변경, 선택 약관 동의 변경, 계정 정보
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public record AccountDto() {

    /**
     * 비밀번호 변경 요청
     */
    @Schema(description = "비밀번호 변경 요청")
    public record PasswordChangeRequest(
            @NotBlank(message = "{violation.currentPassword.required}")
            @Size(max = 100, message = "{violation.currentPassword.size}")
            @Schema(description = "지금 비밀번호", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String currentPassword,

            @NotBlank(message = "{violation.password.required}")
            @Password
            @Schema(description = "새 비밀번호. 8~25자, 영문 대소문자·숫자·특수문자를 각각 포함. 지금 비밀번호와 같으면 안 된다", example = "NewPassword1!", requiredMode = Schema.RequiredMode.REQUIRED)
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

    /**
     * 탈퇴 요청. 비밀번호를 다시 확인한다
     */
    @Schema(description = "탈퇴 요청")
    public record WithdrawRequest(
            @NotBlank(message = "{violation.currentPassword.required}")
            @Size(max = 100, message = "{violation.currentPassword.size}")
            @Schema(description = "지금 비밀번호 (다시 확인)", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String password,

            @Size(max = 200, message = "{violation.withdrawReason.size}")
            @Schema(description = "탈퇴 사유 (선택, 200자까지). 서버 로그에만 남긴다", example = "좋은 인연을 만났어요")
            String reason
    ) implements ActivityReason {}

    /**
     * 선택 약관 동의 변경 요청. 필수 약관(이용약관·개인정보 수집)은 철회할 수 없다 (철회하려면 탈퇴)
     */
    @Schema(description = "선택 약관 동의 변경 요청")
    public record AgreementsUpdateRequest(
            @NotNull(message = "{violation.isLocationAgreed.required}")
            @Schema(description = "위치기반 서비스 동의 (Y/N)", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isLocationAgreed,

            @NotNull(message = "{violation.isMarketingAgreed.required}")
            @Schema(description = "마케팅 활용 동의 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isMarketingAgreed
    ) {}

    /**
     * 약관 동의 상태
     */
    @Schema(description = "약관 동의 상태")
    public record AgreementsResponse(
            @Schema(description = "서비스 이용약관 동의", example = "Y") YesNoCode isTermsAgreed,
            @Schema(description = "개인정보 수집·이용 동의", example = "Y") YesNoCode isPrivacyAgreed,
            @Schema(description = "위치기반 서비스 동의", example = "Y") YesNoCode isLocationAgreed,
            @Schema(description = "마케팅 활용 동의", example = "N") YesNoCode isMarketingAgreed
    ) {}

    /**
     * 계정 정보 (복호화한 값). 본인만 볼 수 있다
     */
    @Schema(description = "계정 정보. 이메일·이름·휴대폰은 바꿀 수 없다")
    public record AccountResponse(
            @Schema(description = "회원 UUID") String userUuid,
            @Schema(description = "이메일", example = "user@example.com") String email,
            @Schema(description = "이름", example = "홍길동") String name,
            @Schema(description = "휴대폰 번호", example = "01012345678") String phoneNumber,
            @Schema(description = "거주 시/도", example = "서울") String city,
            @Schema(description = "거주 구/군", example = "강남구") String district,
            @Schema(description = "가입 경로", example = "LOCAL") LoginProviderCode loginProvider,
            @Schema(description = "약관 동의 상태") AgreementsResponse agreements
    ) {
        public static AccountResponse from(AccountInternalDto.Account account) {
            return new AccountResponse(account.userUuid(), account.email(), account.name(), account.phoneNumber(), account.city(),
                    account.district(), account.loginProvider(), new AgreementsResponse(account.isTermsAgreed(), account.isPrivacyAgreed(),
                    account.isLocationAgreed(), account.isMarketingAgreed()));
        }
    }
}
