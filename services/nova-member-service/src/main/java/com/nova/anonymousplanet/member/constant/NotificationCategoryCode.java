package com.nova.anonymousplanet.member.constant;


import com.nova.anonymousplanet.core.constant.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
 * fileName : NotificationCategoryCode
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원이 끄고 켜는 알림의 묶음. 계정 알림은 묶음이 없고 끌 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum NotificationCategoryCode implements BaseEnum<String> {

    MEETING("MEETING", "모임"),
    FRIEND_CHAT("FRIEND_CHAT", "친구·채팅"),
    INTRODUCTION("INTRODUCTION", "소개"),
    NOTICE("NOTICE", "안내")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }
}
