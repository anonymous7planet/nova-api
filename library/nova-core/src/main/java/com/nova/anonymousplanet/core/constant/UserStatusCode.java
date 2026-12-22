package com.nova.anonymousplanet.core.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant
 * fileName : UserStatusCode
 * author : Jinhong Min
 * date : 2025-10-23
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-10-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum UserStatusCode implements BaseEnum<String> {

    PENDING("PENDING", "가입 대기(승인 전)", false),
    NORMAL("NORMAL", "정상 이용 중", true),
    SUSPENDED("SUSPENDED", "이용 정지", false),
    WITHDRAWN("WITHDRAWN", "탈퇴", false)
    ;

    private final String code;
    private final String desc;
    private final boolean isLoginAllowed;

    @Override
    public String getName() {
        return this.name();
    }

    public boolean isLoginAllowed() {
        return this.isLoginAllowed;
    }

    @JsonCreator
    public static UserStatusCode fromCode(String code) {
        return EnumUtils.fromCode(UserStatusCode.class, code);
    }
}
