package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MatchScoreTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 잘 맞는 정도 점수 계산
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class MatchScoreTest {

    private static MatchingWeightEntity weight(int hobby, int age, int region, int lifestyle) {
        return MatchingWeightEntity.create(new MatchingWeightDto.UpdateRequest(hobby, age, region, lifestyle));
    }

    @ParameterizedTest
    @CsvSource({"40, 25, 20, 15, 10, 22, 10, 5", "25, 25, 35, 15, 6, 22, 18, 5", "0, 0, 100, 0, 0, 0, 50, 0", "33, 33, 33, 1, 8, 29, 17, 0"})
    @DisplayName("비율을 바꾸면 항목마다 만점이 비율에 맞게 바뀐다 (관심사 1/4, 나이 22/25, 사는 곳 1/2, 생활 습관 1/3)")
    void weights(int hobby, int age, int region, int lifestyle, int hobbyScore, int ageScore, int regionScore, int lifestyleScore) {
        UserProfileEntity me = mock(UserProfileEntity.class);
        when(me.getBirthDate()).thenReturn(LocalDate.of(1990, 1, 1));
        when(me.getReligion()).thenReturn(ReligionCode.NONE);
        UserProfileEntity target = mock(UserProfileEntity.class);
        when(target.getBirthDate()).thenReturn(LocalDate.of(1991, 1, 1));
        when(target.getReligion()).thenReturn(ReligionCode.NONE);
        assertThat(MatchScore.of(me, Set.of(HobbyCode.PET), new MatchScore.Region("서울", "강남구"), target, Set.of(HobbyCode.PET), new MatchScore.Region("서울", "중구"),
                SurveyMatch.NONE, weight(hobby, age, region, lifestyle)))
                .isEqualTo(new MatchScore(hobbyScore, ageScore, regionScore, lifestyleScore, SurveyMatch.NONE));
    }

    @Test
    @DisplayName("모두 같으면 100점, 아무 값도 없으면 0점")
    void total() {
        UserProfileEntity profile = mock(UserProfileEntity.class);
        when(profile.getBirthDate()).thenReturn(LocalDate.of(1990, 1, 1));
        when(profile.getIsSmoker()).thenReturn(YesNoCode.NO);
        when(profile.getIsDrinker()).thenReturn(YesNoCode.YES);
        when(profile.getReligion()).thenReturn(ReligionCode.NONE);
        Set<HobbyCode> hobbies = Set.of(HobbyCode.TRAVEL, HobbyCode.MOVIE, HobbyCode.CAFE, HobbyCode.GAME, HobbyCode.PET);
        MatchScore score = MatchScore.of(profile, hobbies, new MatchScore.Region("서울", "강남구"), profile, hobbies, new MatchScore.Region("서울", "강남구"), SurveyMatch.NONE, weight(40, 25, 20, 15));
        assertThat(score).isEqualTo(new MatchScore(40, 25, 20, 15, SurveyMatch.NONE));
        assertThat(score.total()).isEqualTo(100);

        UserProfileEntity empty = mock(UserProfileEntity.class);
        MatchScore.Region nowhere = new MatchScore.Region(null, null);
        assertThat(MatchScore.of(empty, Set.of(), nowhere, empty, Set.of(), nowhere, SurveyMatch.NONE, weight(40, 25, 20, 15)).total()).isZero();
    }

    @Test
    @DisplayName("관심사는 겹치는 것 하나에 10점")
    void hobby() {
        assertThat(MatchScore.hobbyScore(Set.of(HobbyCode.TRAVEL, HobbyCode.MOVIE), Set.of(HobbyCode.MOVIE, HobbyCode.PET))).isEqualTo(10);
    }

    @ParameterizedTest
    @CsvSource({"1990-01-01, 25", "1990-12-31, 25", "1991-01-01, 22", "1989-01-01, 22", "1998-01-01, 1", "1999-01-01, 0", "1950-01-01, 0"})
    @DisplayName("나이는 한 살 차이마다 3점씩 줄고 위아래를 가리지 않는다")
    void age(LocalDate target, int expected) {
        assertThat(MatchScore.ageScore(LocalDate.of(1990, 1, 1), target)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"서울, 강남구, 20", "서울, 중구, 10", "부산, 강남구, 0"})
    @DisplayName("사는 곳은 같은 구 20점, 같은 시 10점. 시가 다르면 구 이름이 같아도 0점")
    void region(String city, String district, int expected) {
        assertThat(MatchScore.regionScore(new MatchScore.Region("서울", "강남구"), new MatchScore.Region(city, district))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"4, 100, 80", "5, 100, 82", "5, 0, 72", "30, 100, 88", "30, 0, 48", "200, 0, 48", "30, 50, 80", "30, 75, 84", "30, 25, 64"})
    @DisplayName("설문이 50점이면 그대로, 높으면 올리고 낮으면 내린다. 5문항이면 10%, 30문항부터 40%이고 5문항보다 적으면 넣지 않는다")
    void survey(int count, int surveyScore, int expected) {
        assertThat(new MatchScore(40, 25, 10, 5, new SurveyMatch(surveyScore, count, java.util.List.of())).total()).isEqualTo(expected);
    }
}
