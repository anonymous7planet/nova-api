package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : UserIntroductionEntity
 * author : Jinhong Min
 * date : 2025-11-25
 * description : 회원 자기소개 (예시 도메인). 가입할 때 1~3개를 받는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_user_introduction")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserIntroductionEntity extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(nullable = false, length = 100)
    private String title; // 질문 제목

    @Column(nullable = false, length = 1000)
    private String content; // 질문 작성 내용

    public static UserIntroductionEntity create(UserEntity user, String title, String content) {
        UserIntroductionEntity introduction = new UserIntroductionEntity();
        introduction.user = user;
        introduction.title = title;
        introduction.content = content;
        return introduction;
    }
}
