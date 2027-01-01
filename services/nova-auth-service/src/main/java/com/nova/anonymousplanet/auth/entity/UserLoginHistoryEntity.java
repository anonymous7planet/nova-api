package com.nova.anonymousplanet.auth.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : UserLoginHistoryEntity
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 접속 기록 한 줄
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@Entity
@Table(name = "tb_user_login_history")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserLoginHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "logged_at", nullable = false)
    private LocalDateTime loggedAt;

    @Column(name = "device_id", length = 128, nullable = false)
    private String deviceId;

    @Column(name = "device_type", length = 30)
    private String deviceType;

    @Column(name = "app_version", length = 30)
    private String appVersion;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    public UserLoginHistoryEntity(Long userId, LocalDateTime loggedAt, String deviceId, String deviceType, String appVersion, String ipAddress) {
        this.userId = userId;
        this.loggedAt = loggedAt;
        this.deviceId = deviceId;
        this.deviceType = deviceType;
        this.appVersion = appVersion;
        this.ipAddress = ipAddress;
    }
}
