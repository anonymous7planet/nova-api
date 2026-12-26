package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : ChatSignalTypeCode
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 앱에 보내는 채팅 신호의 종류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum ChatSignalTypeCode implements BaseEnum<String> {
    NEW_MESSAGE("NEW_MESSAGE", "새 대화"),
    READ("READ", "읽음");

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return name();
    }

    @JsonCreator
    public static ChatSignalTypeCode fromCode(String code) {
        return EnumUtils.fromCode(ChatSignalTypeCode.class, code);
    }
}
