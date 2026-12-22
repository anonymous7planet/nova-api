package com.nova.anonymousplanet.core.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant
 * fileName : LoginProviderCode
 * author : Jinhong Min
 * date : 2026-01-06
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-06      Jinhong Min      최초 생성
 * 2026-12-16      Jinhong Min      nova-sample에서 이동, DANBY → LOCAL
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum LoginProviderCode implements BaseEnum<String> {

    LOCAL("LOCAL", "이메일·비밀번호로 가입"),
    KAKAO("KAKAO", "카카오 계정으로 가입"),
    NAVER("NAVER", "네이버 계정으로 가입"),
    APPLE("APPLE", "애플 계정으로 가입")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static LoginProviderCode fromCode(String code) {
        return EnumUtils.fromCode(LoginProviderCode.class, code);
    }
}
