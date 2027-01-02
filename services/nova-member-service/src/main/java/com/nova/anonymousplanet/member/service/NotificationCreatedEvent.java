package com.nova.anonymousplanet.member.service;


import com.nova.anonymousplanet.member.constant.NotificationTypeCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : NotificationCreatedEvent
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 알림함에 알림이 생겼다. 푸시·이메일을 연결할 때 저장이 끝난 뒤 이 이벤트를 받아 보낸다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public record NotificationCreatedEvent(Long userId, NotificationTypeCode type, Long referenceId) {
}
