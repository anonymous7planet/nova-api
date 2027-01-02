package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : UserPrivacyEntity
 * author : Jinhong Min
 * date : 2025-12-26
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-26      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      Hibernate @Comment(폐기 예정) → JPA 표준 @Column(comment) 로 변경
 * 2026-12-22      Jinhong Min      암호화 칸 길이 100 → 512 (암호화하면 길어져 CI·긴 이메일이 저장되지 않던 문제, Flyway V2)
 * ==============================================
 */
@Entity
@Table(name = "tb_user_privacy", indexes = {
        @Index(name = "idx_user_privacy_city_hash", columnList = "city_hash"),
        @Index(name = "idx_user_privacy_name_hash", columnList = "name_hash")})
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class UserPrivacyEntity extends BaseEntity {

    @Id
    private Long userId; // 내부 PK

    @OneToOne
    @MapsId
    @JoinColumn(name = "user_id")
    private UserEntity user;

    // AES-256 암호화되어 저장되는 실제 데이터
    @Column(nullable = false, unique = true, length = 512, comment = "이메일")
    private String email;

    @Column(nullable = false, unique = true, length = 512, comment = "전화번호")
    private String phoneNumber;

    @Column(unique = true, length = 512, comment = "전화번호 인증 CI (암호화, 없을 수 있음)")
    private String ci;  // 본인 인증시 넘어오는 데이터, 전화번호가 변경되어도 값이 같다. 본인인증을 하지 않은 계정은 null

    @Column(nullable = false, length = 512, comment = "실명")
    private String name; // 실명

    @Column(name = "name_hash", length = 100, comment = "실명 해시 (검색용)")
    private String nameHash;

    @Column(nullable = false, comment = "거주 시/도(암호화)")
    private String city;

    /** 암호화한 값은 저장할 때마다 달라서, 같은 시/도의 회원을 찾을 때는 이 값을 쓴다 */
    @Column(name = "city_hash", length = 100, comment = "거주 시/도 해시 (검색용)")
    private String cityHash;

    @Column(nullable = false, comment = "거주 구/군(암호화)")
    private String district;

    /**
     * 정적 팩토리 메서드 업데이트
     */
    public static UserPrivacyEntity create(UserEntity user, UserAuthCommand.UserPrivacyCommand command) {
        UserPrivacyEntity privacy = new UserPrivacyEntity();

        privacy.user = user;
        privacy.email = command.email();
        privacy.phoneNumber = command.phoneNumber();
        privacy.ci = command.ci();
        privacy.name = command.name();
        privacy.nameHash = command.nameHash();
        privacy.city = command.city();
        privacy.cityHash = command.cityHash();
        privacy.district = command.district();

        return privacy;
    }

    /**
     * 탈퇴 계정의 이메일·휴대폰·CI를 지운다 (UserEntity.releaseIdentity 가 부른다). 중복 금지 칸이라 회원마다 다른 값을 넣는다
     */
    void releaseIdentity(String released) {
        this.email = released;
        this.phoneNumber = released;
        this.ci = null;
    }

    /**
     * 사는 곳을 바꾼다 (암호화한 값과 시/도의 검색용 해시)
     */
    public void changeAddress(String encryptedCity, String cityHash, String encryptedDistrict) {
        this.city = encryptedCity;
        this.cityHash = cityHash;
        this.district = encryptedDistrict;
    }
}
