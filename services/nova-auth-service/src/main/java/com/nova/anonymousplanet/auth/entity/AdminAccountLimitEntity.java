package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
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
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : AdminAccountLimitEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 권한별 인원 제한. 한 줄(id = 1)만 쓰고, null 은 제한 없음이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_admin_account_limit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAccountLimitEntity extends BaseEntity {

    public static final Long ID = 1L;

    @Id
    private Long id = ID;

    @Column(name = "max_system", nullable = false, comment = "최고관리자 최대 인원 (1~10, 제한을 없앨 수 없음)")
    private Integer maxSystem;

    @Column(name = "max_admin", comment = "ADMIN 최대 인원 (NULL: 제한 없음)")
    private Integer maxAdmin;

    @Column(name = "max_manager", comment = "MANAGER 최대 인원 (NULL: 제한 없음)")
    private Integer maxManager;

    @Column(name = "max_analyst", comment = "ANALYST 최대 인원 (NULL: 제한 없음)")
    private Integer maxAnalyst;

    public static AdminAccountLimitEntity of(Integer maxSystem, Integer maxAdmin, Integer maxManager, Integer maxAnalyst) {
        AdminAccountLimitEntity limit = new AdminAccountLimitEntity();
        limit.change(maxSystem, maxAdmin, maxManager, maxAnalyst);
        return limit;
    }

    public void change(Integer maxSystem, Integer maxAdmin, Integer maxManager, Integer maxAnalyst) {
        this.maxSystem = maxSystem;
        this.maxAdmin = maxAdmin;
        this.maxManager = maxManager;
        this.maxAnalyst = maxAnalyst;
    }

    /** 권한의 최대 인원. null 이면 제한 없음 */
    public Integer maxOf(UserRoleCode role) {
        return switch (role) {
            case SYSTEM -> maxSystem;
            case ADMIN -> maxAdmin;
            case MANAGER -> maxManager;
            case ANALYST -> maxAnalyst;
            case USER -> null;
        };
    }
}
