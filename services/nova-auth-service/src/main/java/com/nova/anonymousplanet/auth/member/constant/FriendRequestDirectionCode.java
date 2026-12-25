package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : FriendRequestDirectionCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청 목록의 방향
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum FriendRequestDirectionCode implements BaseEnum<String> {

    RECEIVED("RECEIVED", "받은 요청"),
    SENT("SENT", "보낸 요청")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static FriendRequestDirectionCode fromCode(String code) {
        return EnumUtils.fromCode(FriendRequestDirectionCode.class, code);
    }
}
