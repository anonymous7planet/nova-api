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

    FRIEND_REQUEST_RECEIVED("FRIEND_REQUEST_RECEIVED", "친구 요청을 받음", NotificationCategoryCode.FRIEND_CHAT),   // 관련 번호: 친구 요청
    FRIEND_ACCEPTED("FRIEND_ACCEPTED", "내 친구 요청이 수락됨", NotificationCategoryCode.FRIEND_CHAT),              // 관련 번호: 채팅방
    SIGNUP_APPROVED("SIGNUP_APPROVED", "가입이 승인됨", null),
    SIGNUP_REJECTED("SIGNUP_REJECTED", "가입이 반려됨", null),
    DATING_APPROVED("DATING_APPROVED", "소개팅이 승인됨", NotificationCategoryCode.INTRODUCTION),
    DATING_REJECTED("DATING_REJECTED", "소개팅이 반려됨", NotificationCategoryCode.INTRODUCTION),
    MATCH_APPROVED("MATCH_APPROVED", "맞선이 승인됨", NotificationCategoryCode.INTRODUCTION),
    MATCH_REJECTED("MATCH_REJECTED", "맞선이 반려됨", NotificationCategoryCode.INTRODUCTION),
    DATING_ENDING_SOON("DATING_ENDING_SOON", "소개팅이 곧 끝남 (만 30세, 매달 1일)", NotificationCategoryCode.INTRODUCTION),
    DATING_AGE_ENDED("DATING_AGE_ENDED", "나이가 되어 소개팅이 끝남", NotificationCategoryCode.INTRODUCTION),
    CHAT_ENDING("CHAT_ENDING", "곧 끝나는 대화 (7일째, 하루 전)", NotificationCategoryCode.FRIEND_CHAT),   // 관련 번호: 채팅방
    CHAT_ENDED("CHAT_ENDED", "말이 없어 대화가 끝남", NotificationCategoryCode.FRIEND_CHAT),                // 관련 번호: 채팅방
    INACTIVITY("INACTIVITY", "미접속 안내 (5·7·23·30일)", null),                                   // 관련 번호: 며칠째
    MODE_ENDED("MODE_ENDED", "관리자가 모드를 끝냄", null),
    SANCTIONED("SANCTIONED", "제재를 받음", null),                                  // 관련 번호: 제재
    INQUIRY_ANSWERED("INQUIRY_ANSWERED", "문의에 답변이 달림", null),               // 관련 번호: 문의
    NEW_RECOMMENDATION("NEW_RECOMMENDATION", "새로운 회원이 소개됨", NotificationCategoryCode.INTRODUCTION),          // 관리자가 이어 준 소개. 회원에게는 관리자가 골랐다고 알리지 않는다
    NEW_CHAT("NEW_CHAT", "새 채팅", NotificationCategoryCode.FRIEND_CHAT),                       // 관련 번호: 채팅방
    TODAY_RECOMMENDATION("TODAY_RECOMMENDATION", "오늘의 소개가 도착함", NotificationCategoryCode.INTRODUCTION),
    TODAY_SURVEY("TODAY_SURVEY", "오늘의 맞선 설문이 열림", NotificationCategoryCode.INTRODUCTION)
    ;

    private final String code;
    private final String desc;
    /** 끄고 켜는 묶음. null 이면 끌 수 없다 */
    private final NotificationCategoryCode category;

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
