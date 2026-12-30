package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** 회원 특기 (F-08) */
@Entity
@Table(name = "tb_user_specialty",
        uniqueConstraints = @UniqueConstraint(name = "uk_user_specialty_user_code", columnNames = {"user_id", "specialty_code"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSpecialtyEntity extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, comment = "회원 ID")
    private Long userId;

    @Column(name = "specialty_code", nullable = false, length = 20, comment = "특기 코드 (SpecialtyCode)")
    private SpecialtyCode specialty;

    public static UserSpecialtyEntity create(Long userId, SpecialtyCode specialty) {
        UserSpecialtyEntity entity = new UserSpecialtyEntity();
        entity.userId = userId;
        entity.specialty = specialty;
        return entity;
    }
}
