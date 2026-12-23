package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : UserProfileRepository
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 회원 프로필 저장소 (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface UserProfileRepository extends JpaRepository<UserProfileEntity, Long> {

    /** 닉네임 중복 검사 */
    boolean existsByNickname(String nickname);

    /** 닉네임 중복 검사 (프로필 수정용: 내 프로필은 빼고) */
    boolean existsByNicknameAndIdNot(String nickname, Long id);

    /** 성별 정원에서 자리를 차지하는 회원 수. 탈퇴만 빼고 센다 (정지 회원 포함) */
    @Query("select count(p) from UserProfileEntity p where p.gender = :gender and p.user.status <> :withdrawn")
    long countByGenderAndUserStatusNot(@Param("gender") GenderCode gender, @Param("withdrawn") UserStatusCode withdrawn);

    /** 이 시각부터 가입한 회원 수. 가입하고 탈퇴한 사람도 센다 */
    @Query("select count(p) from UserProfileEntity p where p.user.createdAt >= :since")
    long countSignupsSince(@Param("since") LocalDateTime since);
}
