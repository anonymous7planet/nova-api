package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserProfileEimageEntity
 * author : Jinhong Min
 * date : 2025-11-25
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-25      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      Hibernate @Comment(폐기 예정) → JPA 표준 @Column(comment) 로 변경
 * ==============================================
 */
@Entity
@Table(name = "tb_profile_image")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class UserProfileImageEntity extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, comment = "이미지 URL")
    private String imageUrl;

    @Column(nullable = false, length = 1, comment = "대표 이미지 여부")
    private YesNoCode isMain;

    @Column(nullable = false, comment = "노출 순서")
    private Integer sortOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;
}
