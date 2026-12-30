package com.nova.anonymousplanet.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import com.nova.anonymousplanet.persistence.converter.BaseEnumConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
 * fileName : NotificationTypeCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림 종류. 문장은 앱이 언어에 맞게 만든다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum NotificationTypeCode implements BaseEnum<String> {

    FRIEND_REQUEST_RECEIVED("FRIEND_REQUEST_RECEIVED", "친구 요청을 받음"),   // 관련 번호: 친구 요청
    FRIEND_ACCEPTED("FRIEND_ACCEPTED", "내 친구 요청이 수락됨"),              // 관련 번호: 채팅방
    SIGNUP_APPROVED("SIGNUP_APPROVED", "가입이 승인됨"),
    SIGNUP_REJECTED("SIGNUP_REJECTED", "가입이 반려됨"),
    DATING_APPROVED("DATING_APPROVED", "소개팅이 승인됨"),
    DATING_REJECTED("DATING_REJECTED", "소개팅이 반려됨"),
    SANCTIONED("SANCTIONED", "제재를 받음"),                                  // 관련 번호: 제재
    INQUIRY_ANSWERED("INQUIRY_ANSWERED", "문의에 답변이 달림"),               // 관련 번호: 문의
    NEW_RECOMMENDATION("NEW_RECOMMENDATION", "새로운 회원이 소개됨")          // 관리자가 이어 준 소개. 회원에게는 관리자가 골랐다고 알리지 않는다
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static NotificationTypeCode fromCode(String code) {
        return EnumUtils.fromCode(NotificationTypeCode.class, code);
    }

    @Converter(autoApply = true)
    public static class NotificationTypeCodeConverter extends BaseEnumConverter<NotificationTypeCode, String> {
        public NotificationTypeCodeConverter() {
            super(NotificationTypeCode.class);
        }
    }
}
