package com.nova.anonymousplanet.auth.dto.v1.command;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.LoginProviderCode;

public record UserAuthCommand() {

    /**
     * 계정 만들기에 필요한 값. 모두 암호화하기 전의 원래 값이다. (로그에 남기지 않는다)
     */
    public record RegisterCommand(
            String email,
            String password,
            String name,
            String phoneNumber,
            String ci,
            String city,
            String district,
            YesNoCode isTermsAgreed,
            YesNoCode isPrivacyAgreed,
            YesNoCode isLocationAgreed,
            YesNoCode isMarketingAgreed,
            LoginProviderCode loginProvider
    ) {
        /** 비밀번호·개인정보가 로그에 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "RegisterCommand[loginProvider=" + loginProvider + "]";
        }
    }

    public record UserPrivacyCommand(
            String email,      // 암호화
            String phoneNumber,// 암호화
            String ci,         // 암호화
            String name,       // 암호화
            String city,       // 암호화
            String district    // 암호화
    ) {}
}
