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
 * fileName : UserProfileImageEntity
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

    @Column(name = "id_photo_yn", nullable = false, length = 1, comment = "증명사진 여부 (회원마다 최대 1장)")
    private YesNoCode idPhoto;

    @Column(nullable = false, comment = "노출 순서")
    private Integer sortOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    /**
     * @param imageKey  파일 저장소의 키 (회원uuid/파일이름.jpg). 칸 이름은 imageUrl 이지만 주소가 아니라 키를 저장한다
     * @param sortOrder 노출 순서 (1부터). 1번이 대표 사진
     * @param idPhoto   증명사진인지. 대표 사진과 관계없다
     */
    public static UserProfileImageEntity create(UserEntity user, String imageKey, int sortOrder, boolean idPhoto) {
        return UserProfileImageEntity.builder()
                .user(user)
                .imageUrl(imageKey)
                .sortOrder(sortOrder)
                .isMain(sortOrder == 1 ? YesNoCode.YES : YesNoCode.NO)
                .idPhoto(idPhoto ? YesNoCode.YES : YesNoCode.NO)
                .build();
    }

    public void changeIdPhoto(boolean idPhoto) {
        this.idPhoto = idPhoto ? YesNoCode.YES : YesNoCode.NO;
    }
}
