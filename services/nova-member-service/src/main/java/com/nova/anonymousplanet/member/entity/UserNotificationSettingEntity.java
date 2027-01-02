package com.nova.anonymousplanet.member.entity;


import com.nova.anonymousplanet.member.constant.NotificationCategoryCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : UserNotificationSettingEntity
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 알림 설정. 줄이 없으면 모두 켜진 것이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_notification_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserNotificationSettingEntity extends BaseEntity {

    @Id
    @Column(name = "user_id", comment = "회원 ID")
    private Long userId;

    @Column(name = "meeting_yn", nullable = false, length = 1)
    private YesNoCode meeting;

    @Column(name = "friend_chat_yn", nullable = false, length = 1)
    private YesNoCode friendChat;

    @Column(name = "introduction_yn", nullable = false, length = 1)
    private YesNoCode introduction;

    @Column(name = "notice_yn", nullable = false, length = 1)
    private YesNoCode notice;

    public static UserNotificationSettingEntity create(Long userId) {
        UserNotificationSettingEntity setting = new UserNotificationSettingEntity();
        setting.userId = userId;
        setting.change(true, true, true, true);
        return setting;
    }

    public void change(boolean meeting, boolean friendChat, boolean introduction, boolean notice) {
        this.meeting = code(meeting);
        this.friendChat = code(friendChat);
        this.introduction = code(introduction);
        this.notice = code(notice);
    }

    public boolean isOn(NotificationCategoryCode category) {
        return switch (category) {
            case MEETING -> meeting == YesNoCode.YES;
            case FRIEND_CHAT -> friendChat == YesNoCode.YES;
            case INTRODUCTION -> introduction == YesNoCode.YES;
            case NOTICE -> notice == YesNoCode.YES;
        };
    }

    private static YesNoCode code(boolean on) {
        return on ? YesNoCode.YES : YesNoCode.NO;
    }
}
