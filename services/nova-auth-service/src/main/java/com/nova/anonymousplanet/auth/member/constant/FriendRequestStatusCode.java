package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : FriendRequestStatusCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청 상태. 7일이 지난 PENDING 은 저장 값을 바꾸지 않고 끝난 것으로 본다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum FriendRequestStatusCode implements BaseEnum<String> {

    PENDING("PENDING", "대기 중"),
    ACCEPTED("ACCEPTED", "친구"),
    REJECTED("REJECTED", "거절"),
    CANCELLED("CANCELLED", "취소"),
    ENDED("ENDED", "종료")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static FriendRequestStatusCode fromCode(String code) {
        return EnumUtils.fromCode(FriendRequestStatusCode.class, code);
    }

    @Converter(autoApply = true)
    public static class FriendRequestStatusCodeConverter extends BaseEnumConverter<FriendRequestStatusCode, String> {
        public FriendRequestStatusCodeConverter() {
            super(FriendRequestStatusCode.class);
        }
    }
}
