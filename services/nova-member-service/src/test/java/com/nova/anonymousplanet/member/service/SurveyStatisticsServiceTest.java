package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.dto.v1.SurveyStatisticsDto;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyStatisticsServiceTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 설문 통계: 보기별 수와 비율, 답변이 적을 때 가리기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class SurveyStatisticsServiceTest {

    private static final SurveyQuestionDto.SearchRequest ALL = new SurveyQuestionDto.SearchRequest(null, null, null, null, null);

    private final SurveyQuestionRepository questions = mock(SurveyQuestionRepository.class);
    private final SurveyAnswerRepository answers = mock(SurveyAnswerRepository.class);
    private final SurveyStatisticsService service = new SurveyStatisticsService(questions, answers);

    private static SurveyQuestionEntity question(Long id) {
        SurveyQuestionEntity question = SurveyQuestionEntity.create(new SurveyQuestionDto.SaveRequest(SurveyCategoryCode.MONEY, "질문", "Question", null, null,
                List.of(new SurveyQuestionDto.Choice("집", "Home", null, null), new SurveyQuestionDto.Choice("산", "Mountain", null, null),
                        new SurveyQuestionDto.Choice("바다", "Sea", null, null)), null, null, null, null, null), 10);
        ReflectionTestUtils.setField(question, "id", id);
        return question;
    }

    private void given(SurveyQuestionEntity... found) {
        Page<SurveyQuestionEntity> page = new PageImpl<>(List.of(found), PageRequest.of(0, 20), found.length);
        when(questions.search(null, null, null, PageRequest.of(0, 20))).thenReturn(page);
    }

    @Test
    @DisplayName("보기별 수와 비율을 보기 순서대로 돌려주고, 아무도 고르지 않은 보기는 0이다")
    void counts() {
        given(question(1L), question(2L));
        when(answers.countChoices(List.of(1L, 2L))).thenReturn(List.of(
                new SurveyAnswerRepository.ChoiceCount(1L, 3, 2), new SurveyAnswerRepository.ChoiceCount(1L, 1, 4)));

        List<SurveyStatisticsDto.QuestionResponse> result = service.getQuestions(ALL).content();

        assertThat(result.getFirst().answers()).isEqualTo(6);
        assertThat(result.getFirst().hidden()).isFalse();
        assertThat(result.getFirst().choices()).containsExactly(new SurveyStatisticsDto.ChoiceResponse(1, "집", 4L, 66.7),
                new SurveyStatisticsDto.ChoiceResponse(2, "산", 0L, 0.0), new SurveyStatisticsDto.ChoiceResponse(3, "바다", 2L, 33.3));
        assertThat(result.get(1).answers()).as("답변이 없는 문항").isZero();
        assertThat(result.get(1).hidden()).isTrue();
    }

    @Test
    @DisplayName("답변이 4개면 보기별 수를 가리고, 5개부터 보여 준다")
    void hidesFewAnswers() {
        given(question(1L), question(2L));
        when(answers.countChoices(any())).thenReturn(List.of(
                new SurveyAnswerRepository.ChoiceCount(1L, 1, 4), new SurveyAnswerRepository.ChoiceCount(2L, 1, 5)));

        List<SurveyStatisticsDto.QuestionResponse> result = service.getQuestions(ALL).content();

        assertThat(result.getFirst().answers()).isEqualTo(4);
        assertThat(result.getFirst().hidden()).isTrue();
        assertThat(result.getFirst().choices()).allSatisfy(choice -> {
            assertThat(choice.count()).isNull();
            assertThat(choice.rate()).isNull();
        });
        assertThat(result.get(1).hidden()).isFalse();
        assertThat(result.get(1).choices().getFirst().rate()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("문항이 없으면 답변을 세지 않는다")
    void empty() {
        given();
        assertThat(service.getQuestions(ALL).content()).isEmpty();
        verify(answers, never()).countChoices(any());
    }
}
