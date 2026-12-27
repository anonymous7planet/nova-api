package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserHobbyEntity
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 회원 관심사 (예시 도메인). 가입할 때 1~5개를 받는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_hobby",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_hobby_user_code", columnNames = {"user_id", "hobby_code"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserHobbyEntity extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, comment = "회원 ID")
    private Long userId;

    @Column(name = "hobby_code", nullable = false, length = 20, comment = "관심사 코드 (HobbyCode)")
    private HobbyCode hobby;

    public static UserHobbyEntity create(Long userId, HobbyCode hobby) {
        UserHobbyEntity entity = new UserHobbyEntity();
        entity.userId = userId;
        entity.hobby = hobby;
        return entity;
    }
}
