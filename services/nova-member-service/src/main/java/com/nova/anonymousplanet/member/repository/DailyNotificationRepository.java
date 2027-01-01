package com.nova.anonymousplanet.member.repository;


import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.repository
 * fileName : DailyNotificationRepository
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 하루 한 번 알림을 받을 회원
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
public interface DailyNotificationRepository extends Repository<UserProfileEntity, Long> {

    /** 소개팅/맞선을 켜고 소개받을 항목을 다 채운 정상 회원 */
    @Query("select p.id from UserProfileEntity p where p.id > :afterId"
            + " and p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES"
            + " and p.accountStatus = com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL"
            + " " + UserRecommendationRepository.COMPLETE + " order by p.id")
    List<Long> findRecommendationTargets(@Param("afterId") Long afterId, Limit limit);

    /** 답할 설문이 있는 맞선 회원. 답한 적이 없거나 askedBefore 전에 답한 공개 문항이 있다 */
    @Query("""
            select p.id from UserProfileEntity p where p.id > :afterId
              and p.datingEnabled = com.nova.anonymousplanet.core.constant.YesNoCode.YES
              and p.accountStatus = com.nova.anonymousplanet.core.constant.UserStatusCode.NORMAL
              and p.serviceMode = com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH
              and exists (select 1 from SurveyQuestionEntity q where q.visible = com.nova.anonymousplanet.core.constant.YesNoCode.YES
                and not exists (select 1 from SurveyAnswerEntity a where a.userId = p.id and a.questionId = q.id and a.surveyDate > :askedBefore))
            order by p.id
            """)
    List<Long> findSurveyTargets(@Param("askedBefore") LocalDate askedBefore, @Param("afterId") Long afterId, Limit limit);
}
