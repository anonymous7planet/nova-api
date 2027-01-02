package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.configuration.SurveyProperties;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyDto;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Limit;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문: 하루가 바뀌는 때, 제출 규칙, 맞선 회원 제한, 언어
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SurveyServiceTest {

    private static final Long USER = 1L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    private final SurveyQuestionRepository questions = mock(SurveyQuestionRepository.class);
    private final SurveyAnswerRepository answers = mock(SurveyAnswerRepository.class);
    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final UserProfileEntity profile = mock(UserProfileEntity.class);
    private final SurveyService service = service("2026-12-25T04:00:00Z", "Asia/Seoul"); // 한국 시간 13시 정각

    private SurveyService service(String now, String zone) {
        Clock clock = Clock.fixed(Instant.parse(now), ZoneId.of(zone));
        return new SurveyService(questions, answers, profiles,
                new ServiceModeService(new ServiceModeProperties(24, 31), profiles, mock(DatingItemService.class), clock), new SurveyProperties(2), clock);
    }

    private static SurveyQuestionEntity question(Long id, String questionJa) {
        SurveyQuestionEntity question = SurveyQuestionEntity.create(new SurveyQuestionDto.SaveRequest(SurveyCategoryCode.MONEY, "질문", "Question", questionJa, null,
                List.of(new SurveyQuestionDto.Choice("집", "Home", null, "家"), new SurveyQuestionDto.Choice("산", "Mountain", null, null)), null, null, null, null, null), 10);
        ReflectionTestUtils.setField(question, "id", id);
        return question;
    }

    private static SurveyDto.SubmitRequest submit(long... questionAndChoice) {
        return new SurveyDto.SubmitRequest(java.util.stream.IntStream.range(0, questionAndChoice.length / 2)
                .mapToObj(i -> new SurveyDto.Answer(questionAndChoice[i * 2], (int) questionAndChoice[i * 2 + 1], null)).toList());
    }

    private void assertRejected(SurveyDto.SubmitRequest request, MemberErrorCode code) {
        assertThatThrownBy(() -> service.submit(USER, request))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
        verify(answers, never()).saveAll(any());
    }

    @BeforeEach
    void setUp() {
        when(profile.getBirthDate()).thenReturn(LocalDate.of(1980, 5, 5)); // 맞선만 쓰는 나이
        when(profile.isDatingEnabled()).thenReturn(true);
        when(profiles.findById(USER)).thenReturn(Optional.of(profile));
        when(profiles.findForUpdate(USER)).thenReturn(Optional.of(profile));
        List<SurveyQuestionEntity> today = List.of(question(7L, "質問"), question(9L, null));
        when(questions.findUnanswered(eq(USER), any(), eq(Limit.of(2)))).thenReturn(today);
    }

    @ParameterizedTest
    @CsvSource({"2026-12-25T03:59:59Z,2026-12-24,2026-12-25T13:00", "2026-12-25T04:00:00Z,2026-12-25,2026-12-26T13:00",
            "2026-12-25T15:30:00Z,2026-12-25,2026-12-26T13:00", "2026-12-26T03:59:59Z,2026-12-25,2026-12-26T13:00"})
    @DisplayName("한국 시간 13시에 설문 날짜가 바뀐다. 자정에는 바뀌지 않는다")
    void surveyDate(String now, LocalDate surveyDate, LocalDateTime nextOpensAt) {
        SurveyDto.TodayResponse response = service(now, "Asia/Seoul").getToday(USER, "ko");
        verify(answers).existsByUserIdAndSurveyDate(USER, surveyDate);
        assertThat(response.nextOpensAt()).isEqualTo(nextOpensAt);
        assertThat(service(now, "UTC").getToday(USER, "ko").nextOpensAt()).as("서버 시간대로 나간다").isEqualTo(nextOpensAt.minusHours(9));
    }

    @Test
    @DisplayName("오늘의 질문은 요청한 언어로 나가고, 없으면 한국어다. 보기 번호는 1부터다")
    void language() {
        SurveyDto.TodayResponse japanese = service.getToday(USER, "ja");
        assertThat(japanese.submitted()).isFalse();
        assertThat(japanese.questions()).extracting(SurveyDto.QuestionItem::question).containsExactly("質問", "질문");
        assertThat(service.getToday(USER, "en").questions().getFirst().choices())
                .containsExactly(new SurveyDto.ChoiceItem(1, "Home"), new SurveyDto.ChoiceItem(2, "Mountain"));
        assertThat(service.getToday(USER, "zh").questions().getFirst().choices())
                .containsExactly(new SurveyDto.ChoiceItem(1, "家"), new SurveyDto.ChoiceItem(2, "산"));
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("제출: 고른 보기를 설문 날짜와 함께 저장하고, 제출한 것으로 돌려준다")
    void submitAnswers() {
        SurveyDto.TodayResponse response = service.submit(USER, submit(9, 2, 7, 1));
        assertThat(response.submitted()).isTrue();
        assertThat(response.questions()).isEmpty();
        ArgumentCaptor<List<SurveyAnswerEntity>> saved = ArgumentCaptor.forClass(List.class);
        verify(answers).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(SurveyAnswerEntity::getQuestionId, SurveyAnswerEntity::getChoiceNo, SurveyAnswerEntity::getSurveyDate)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(7L, 1, TODAY), org.assertj.core.groups.Tuple.tuple(9L, 2, TODAY));
    }

    @Test
    @DisplayName("오늘 이미 냈으면 409이고, 조회하면 질문이 나오지 않는다")
    void alreadySubmitted() {
        when(answers.existsByUserIdAndSurveyDate(USER, TODAY)).thenReturn(true);
        assertRejected(submit(7, 1, 9, 1), MemberErrorCode.SURVEY_ALREADY_SUBMITTED);
        SurveyDto.TodayResponse response = service.getToday(USER, "ko");
        assertThat(response.submitted()).isTrue();
        assertThat(response.questions()).isEmpty();
    }

    @Test
    @DisplayName("오늘의 질문과 다르면 409: 일부만 답함, 다른 문항, 같은 문항 두 번, 없는 보기")
    void changed() {
        assertRejected(submit(7, 1), MemberErrorCode.SURVEY_CHANGED);
        assertRejected(submit(7, 1, 8, 1), MemberErrorCode.SURVEY_CHANGED);
        assertRejected(submit(7, 1, 7, 2), MemberErrorCode.SURVEY_CHANGED);
        assertRejected(submit(7, 1, 9, 1, 8, 1), MemberErrorCode.SURVEY_CHANGED);
        assertRejected(submit(7, 1, 9, 3), MemberErrorCode.SURVEY_CHANGED);
    }

    @Test
    @DisplayName("새 질문이 모자란 날에만 1년이 지난 질문으로 채운다. 1년이 되는 날부터 다시 묻는다")
    void asksAgain() {
        service.getToday(USER, "ko");
        verify(questions, never()).findOutdated(any(), any(), any(), any());

        List<SurveyQuestionEntity> fresh = List.of(question(7L, null));
        List<SurveyQuestionEntity> old = List.of(question(3L, null));
        when(questions.findUnanswered(eq(USER), any(), eq(Limit.of(2)))).thenReturn(fresh);
        when(questions.findOutdated(USER, LocalDate.of(2025, 12, 25), YesNoCode.YES, Limit.of(1))).thenReturn(old);
        assertThat(service.getToday(USER, "ko").questions()).extracting(SurveyDto.QuestionItem::questionId).containsExactly(7L, 3L);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("다시 물은 질문은 예전 답을 새 답으로 바꾸고, 처음 답한 질문만 새로 저장한다")
    void replacesOldAnswer() {
        SurveyAnswerEntity old = SurveyAnswerEntity.create(USER, 9L, 1, null, LocalDate.of(2025, 12, 1));
        when(answers.findByUserIdAndQuestionIdIn(eq(USER), any())).thenReturn(List.of(old));

        service.submit(USER, submit(7, 1, 9, 2));

        assertThat(old.getChoiceNo()).isEqualTo(2);
        assertThat(old.getSurveyDate()).isEqualTo(TODAY);
        ArgumentCaptor<List<SurveyAnswerEntity>> saved = ArgumentCaptor.forClass(List.class);
        verify(answers).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(SurveyAnswerEntity::getQuestionId).containsExactly(7L);
    }

    @Test
    @DisplayName("소개팅 회원은 403이고, 맞선을 고르면 쓸 수 있다")
    void matchOnly() {
        when(profile.getBirthDate()).thenReturn(LocalDate.of(2000, 1, 1)); // 둘 다 고를 수 있는 나이
        assertRejected(submit(7, 1, 9, 1), MemberErrorCode.SURVEY_MATCH_ONLY);
        assertThatThrownBy(() -> service.getToday(USER, "ko"))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.SURVEY_MATCH_ONLY));
        when(profile.getSelectedMode()).thenReturn(ServiceModeCode.MATCH);
        assertThat(service.getToday(USER, "ko").questions()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 4})
    @DisplayName("하루 문항 수는 1~3개만 된다")
    void dailyCount(int count) {
        assertThatThrownBy(() -> new SurveyProperties(count)).isInstanceOf(IllegalArgumentException.class);
        assertThat(List.of(new SurveyProperties(1), new SurveyProperties(3))).hasSize(2);
    }

    @Test
    @DisplayName("소개팅/맞선을 끈 회원은 설문에 답할 수 없다")
    void datingOff() {
        when(profile.isDatingEnabled()).thenReturn(false);
        assertRejected(submit(7, 1, 9, 2), MemberErrorCode.SURVEY_MATCH_ONLY);
    }
}
