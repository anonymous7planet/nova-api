package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.sample.constant.HobbyCode;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MatchScore
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 두 회원이 잘 맞는 정도 (100점). 관심사·나이·사는 곳·생활 습관을 관리자가 정한 비율(MatchingWeightEntity)로 더한다. 맞선은 설문으로 올리거나 내린다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record MatchScore(int hobby, int age, int region, int lifestyle, SurveyMatch survey) {

    /** 비율을 곱하기 전의 만점 */
    private static final int MAX_HOBBY = 40;
    private static final int MAX_AGE = 25;
    private static final int MAX_REGION = 20;
    private static final int MAX_LIFESTYLE = 15;

    /** 사는 곳. DB 값은 암호문이라 같은 곳이어도 서로 다르므로, 복호화한 값을 넣어야 한다 */
    public record Region(String city, String district) {
    }

    public static MatchScore of(UserProfileEntity me, Set<HobbyCode> myHobbies, Region myRegion,
                                UserProfileEntity target, Set<HobbyCode> targetHobbies, Region targetRegion, SurveyMatch survey,
                                MatchingWeightEntity weight) {
        return new MatchScore(
                weigh(hobbyScore(myHobbies, targetHobbies), MAX_HOBBY, weight.getHobby()),
                weigh(ageScore(me.getBirthDate(), target.getBirthDate()), MAX_AGE, weight.getAge()),
                weigh(regionScore(myRegion, targetRegion), MAX_REGION, weight.getRegion()),
                weigh(same(me.getIsSmoker(), target.getIsSmoker()) + same(me.getIsDrinker(), target.getIsDrinker())
                        + same(me.getReligion(), target.getReligion()), MAX_LIFESTYLE, weight.getLifestyle()), survey);
    }

    /** 만점이 max 인 점수를 만점이 비율인 점수로 바꾼다. 네 비율을 더하면 100이므로 총점은 100을 넘지 않는다 */
    private static int weigh(int score, int max, int weight) {
        return Math.round((float) score * weight / max);
    }

    /**
     * 프로필 점수를 설문으로 올리거나 내린다. 설문이 50점보다 높으면 올리고, 낮으면 내리고, 함께 답한 문항이 많을수록 크게 바꾼다.
     * 두 점수를 그냥 섞으면, 설문에 답한 회원이 답하지 않은 회원보다 점수가 낮아지기 쉽다
     */
    public int total() {
        int profile = hobby + age + region + lifestyle;
        double change = survey.weight() / 100.0 * (survey.score() - 50) / 50;
        return (int) Math.round(profile + change * (change > 0 ? 100 - profile : profile));
    }

    /** 겹치는 관심사 하나에 10점, 4개부터는 만점 */
    static int hobbyScore(Set<HobbyCode> mine, Set<HobbyCode> target) {
        return (int) Math.min(4, mine.stream().filter(target::contains).count()) * 10;
    }

    /** 동갑이면 25점, 한 살 차이마다 3점씩 줄어 9살부터 0점 */
    static int ageScore(LocalDate mine, LocalDate target) {
        if (mine == null || target == null) {
            return 0;
        }
        return (int) Math.max(0, 25 - 3 * Math.abs(ChronoUnit.YEARS.between(mine, target)));
    }

    /** 같은 구/군 20점, 같은 시/도 10점 */
    static int regionScore(Region mine, Region target) {
        if (mine.city() == null || !mine.city().equals(target.city())) {
            return 0;
        }
        return mine.district() != null && mine.district().equals(target.district()) ? 20 : 10;
    }

    /** 같으면 5점. 값이 없으면 같다고 보지 않는다 */
    private static int same(Object mine, Object target) {
        return mine != null && mine.equals(target) ? 5 : 0;
    }
}
