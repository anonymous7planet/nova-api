package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import io.swagger.v3.oas.annotations.media.Schema;

/** 회원 화면에 함께 내려주는 계정 정보. 원본은 auth 가 가진다 */
public class AccountDto {

    public record AgreementsResponse(
            @Schema(description = "서비스 이용약관 동의", example = "Y") YesNoCode isTermsAgreed,
            @Schema(description = "개인정보 수집·이용 동의", example = "Y") YesNoCode isPrivacyAgreed,
            @Schema(description = "위치기반 서비스 동의", example = "Y") YesNoCode isLocationAgreed,
            @Schema(description = "마케팅 활용 동의", example = "N") YesNoCode isMarketingAgreed
    ) {}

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
