package com.nova.anonymousplanet.auth.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.constant
 * fileName : VerificationPurposeCode
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 이메일 인증번호의 용도. 용도마다 번호와 횟수를 따로 관리해, 한 용도로 받은 번호를 다른 곳에 쓸 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum VerificationPurposeCode implements BaseEnum<String> {

    PASSWORD_RESET("PASSWORD_RESET", "비밀번호 찾기"),
    SIGNUP("SIGNUP", "가입 이메일 인증"),
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static VerificationPurposeCode fromCode(String code) {
        return EnumUtils.fromCode(VerificationPurposeCode.class, code);
    }
}
