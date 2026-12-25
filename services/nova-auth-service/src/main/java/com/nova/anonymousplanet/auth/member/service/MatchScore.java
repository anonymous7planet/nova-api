package com.nova.anonymousplanet.auth.member.service;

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
 * description : 두 회원이 잘 맞는 정도 (100점). 관심사 40 + 나이 25 + 사는 곳 20 + 생활 습관 15. 맞선은 설문으로 올리거나 내린다. 비율은 시작값이고, 소개 기록이 쌓이면 조정한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record MatchScore(int hobby, int age, int region, int lifestyle, SurveyMatch survey) {

    /** 사는 곳. DB 값은 암호문이라 같은 곳이어도 서로 다르므로, 복호화한 값을 넣어야 한다 */
    public record Region(String city, String district) {
    }

    public static MatchScore of(UserProfileEntity me, Set<HobbyCode> myHobbies, Region myRegion,
                                UserProfileEntity target, Set<HobbyCode> targetHobbies, Region targetRegion, SurveyMatch survey) {
        return new MatchScore(
                hobbyScore(myHobbies, targetHobbies),
                ageScore(me.getBirthDate(), target.getBirthDate()),
                regionScore(myRegion, targetRegion),
                same(me.getIsSmoker(), target.getIsSmoker()) + same(me.getIsDrinker(), target.getIsDrinker())
                        + same(me.getReligion(), target.getReligion()), survey);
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
