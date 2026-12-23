package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.core.constant.GenderCode;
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
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : SignupLimitEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 가입 인원 제한. 한 줄(id = 1)만 쓰고, 그 줄은 Flyway(V5)가 만든다. null은 제한 없음
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_signup_limit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SignupLimitEntity extends BaseEntity {

    public static final Long ID = 1L;

    @Id
    private Long id = ID;

    @Column(name = "max_male", comment = "남성 정원 (NULL: 제한 없음)")
    private Integer maxMale;

    @Column(name = "max_female", comment = "여성 정원 (NULL: 제한 없음)")
    private Integer maxFemale;

    @Column(name = "max_other", comment = "성별 기타 정원 (NULL: 제한 없음)")
    private Integer maxOther;

    @Column(name = "max_daily", comment = "하루 가입자 수 (NULL: 제한 없음)")
    private Integer maxDaily;

    public static SignupLimitEntity of(Integer maxMale, Integer maxFemale, Integer maxOther, Integer maxDaily) {
        SignupLimitEntity limit = new SignupLimitEntity();
        limit.change(maxMale, maxFemale, maxOther, maxDaily);
        return limit;
    }

    public void change(Integer maxMale, Integer maxFemale, Integer maxOther, Integer maxDaily) {
        this.maxMale = maxMale;
        this.maxFemale = maxFemale;
        this.maxOther = maxOther;
        this.maxDaily = maxDaily;
    }

    /** 성별 정원. null이면 제한 없음 */
    public Integer maxOf(GenderCode gender) {
        return switch (gender) {
            case MALE -> maxMale;
            case FEMALE -> maxFemale;
            case OTHER -> maxOther;
        };
    }
}
