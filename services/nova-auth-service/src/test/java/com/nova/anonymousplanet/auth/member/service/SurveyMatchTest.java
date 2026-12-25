package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.auth.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.auth.member.repository.SurveyAnswerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SurveyMatchTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 설문 답변 비교: 중요도, 비교 방법, 비슷한 분류
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SurveyMatchTest {

    private final List<SurveyAnswerRepository.Row> mine = new ArrayList<>();
    private final Map<Long, Integer> theirs = new HashMap<>();

    /** 두 회원이 함께 답한 문항. 보기는 4개다 */
    private void answer(SurveyCategoryCode category, int importance, SurveyCompareCode compare, int myChoice, int theirChoice) {
        long id = mine.size() + 1L;
        SurveyQuestionDto.Choice choice = new SurveyQuestionDto.Choice("보기", "Choice", null, null);
        SurveyQuestionEntity question = SurveyQuestionEntity.create(
                new SurveyQuestionDto.SaveRequest(category, "질문", "Question", null, null, List.of(choice, choice, choice, choice)), 10);
        question.changeMatching(importance, compare);
        ReflectionTestUtils.setField(question, "id", id);
        mine.add(new SurveyAnswerRepository.Row(SurveyAnswerEntity.create(1L, id, myChoice, LocalDate.of(2026, 12, 25)), question));
        theirs.put(id, theirChoice);
    }

    private void answers(SurveyCategoryCode category, int same, int different) {
        for (int i = 0; i < same + different; i++) {
            answer(category, 2, SurveyCompareCode.SAME, 1, i < same ? 1 : 2);
        }
    }

    @ParameterizedTest
    @CsvSource({"SAME, 1, 1, 4, 1", "SAME, 1, 2, 4, 0", "CLOSE, 2, 2, 4, 1", "CLOSE, 1, 3, 3, 0", "CLOSE, 2, 3, 3, 0.5", "CLOSE, 4, 1, 4, 0", "CLOSE, 1, 2, 2, 0"})
    @DisplayName("SAME 은 같아야 1점, CLOSE 는 가까울수록 1점에 가깝고 양 끝이면 0점")
    void similarity(SurveyCompareCode compare, int my, int their, int choices, double expected) {
        assertThat(SurveyMatch.similarity(compare, my, their, choices)).isEqualTo(expected);
    }

    @Test
    @DisplayName("중요도가 큰 문항이 점수를 더 크게 바꾼다")
    void importance() {
        answer(SurveyCategoryCode.FAMILY, 3, SurveyCompareCode.SAME, 1, 1);
        answer(SurveyCategoryCode.LEISURE, 1, SurveyCompareCode.SAME, 1, 2);
        assertThat(SurveyMatch.of(mine, theirs).score()).isEqualTo(75);
    }

    @Test
    @DisplayName("한 사람만 답한 문항은 세지 않는다")
    void onlyShared() {
        answers(SurveyCategoryCode.MONEY, 6, 0);
        theirs.remove(1L);
        theirs.put(99L, 1);
        SurveyMatch match = SurveyMatch.of(mine, theirs);
        assertThat(match.count()).isEqualTo(5);
        assertThat(match.score()).isEqualTo(100);
        assertThat(SurveyMatch.of(mine, Map.of())).isEqualTo(SurveyMatch.NONE);
    }

    @ParameterizedTest
    @CsvSource({"4, 0", "5, 10", "6, 11", "17, 24", "29, 38", "30, 40", "31, 40"})
    @DisplayName("비율은 함께 답한 문항이 많을수록 커진다")
    void weight(int count, int expected) {
        assertThat(new SurveyMatch(50, count, List.of()).weight()).isEqualTo(expected);
    }

    @Test
    @DisplayName("비슷한 분류: 3문항 이상이고 70% 이상 맞아야 하며, 비슷한 것부터 3개까지")
    void similar() {
        answers(SurveyCategoryCode.MONEY, 2, 0);       // 문항이 모자람
        answers(SurveyCategoryCode.DATING, 2, 1);      // 67%
        answers(SurveyCategoryCode.FAMILY, 3, 1);      // 75%
        answers(SurveyCategoryCode.WORK, 3, 0);        // 100%
        assertThat(SurveyMatch.of(mine, theirs).similar()).containsExactly(SurveyCategoryCode.WORK, SurveyCategoryCode.FAMILY);
        answers(SurveyCategoryCode.LIFE, 4, 0);
        answers(SurveyCategoryCode.CONFLICT, 4, 0);
        assertThat(SurveyMatch.of(mine, theirs).similar()).hasSize(3).doesNotContain(SurveyCategoryCode.FAMILY);
    }

    @Test
    @DisplayName("함께 답한 문항이 5개보다 적으면 비슷한 분류도 알려 주지 않는다")
    void tooFew() {
        answers(SurveyCategoryCode.MONEY, 4, 0);
        assertThat(SurveyMatch.of(mine, theirs).similar()).isEmpty();
        answers(SurveyCategoryCode.MONEY, 1, 0);
        assertThat(SurveyMatch.of(mine, theirs).similar()).containsExactly(SurveyCategoryCode.MONEY);
    }
}
