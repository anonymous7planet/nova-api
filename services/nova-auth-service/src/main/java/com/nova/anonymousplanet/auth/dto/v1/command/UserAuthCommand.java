package com.nova.anonymousplanet.auth.dto.v1.command;

import java.time.LocalDate;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1.command
 * fileName : UserAuthCommand
 * author : Jinhong Min
 * date : 2026-01-24
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record UserAuthCommand() {

    /**
     * 이메일·비밀번호 계정 만들기에 필요한 값. 모두 암호화하기 전의 원래 값이다. (로그에 남기지 않는다)
     *
     * @param ci 본인인증 CI. 본인인증을 하지 않는 서비스는 null
     */
    public record RegisterCommand(
            String email,
            String password,
            String name,
            String phoneNumber,
            String ci,
            String city,
            String district,
            LocalDate birthDate,
            GenderCode gender,
            YesNoCode isTermsAgreed,
            YesNoCode isPrivacyAgreed,
            YesNoCode isLocationAgreed,
            YesNoCode isMarketingAgreed
    ) {
        /** 비밀번호·개인정보가 로그에 찍히지 않게 한다 */
        @Override
        public String toString() {
            return "RegisterCommand[***]";
        }
    }

    public record UserPrivacyCommand(
            String email,      // 암호화
            String phoneNumber,// 암호화
            String ci,         // 암호화
            String name,       // 암호화
            String nameHash,   // 검색용 해시
            String city,       // 암호화
            String cityHash,   // 검색용 해시
            String district    // 암호화
    ) {}
}
