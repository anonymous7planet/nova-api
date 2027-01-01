package com.nova.anonymousplanet.member.repository;


import com.nova.anonymousplanet.member.entity.UserNotificationSettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : UserNotificationSettingRepository
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 알림 설정
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserNotificationSettingRepository extends JpaRepository<UserNotificationSettingEntity, Long> {
}
