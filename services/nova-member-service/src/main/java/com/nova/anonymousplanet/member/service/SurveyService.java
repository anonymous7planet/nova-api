package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.configuration.SurveyProperties;
import com.nova.anonymousplanet.member.dto.v1.SurveyDto;
import com.nova.anonymousplanet.member.entity.SurveyAnswerEntity;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 답변. 맞선 회원에게 매일 한국 시간 13시부터 24시간 동안 문항을 조금씩 묻는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(SurveyProperties.class)
public class SurveyService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalTime OPENS_AT = LocalTime.of(13, 0);
    /** 생각은 바뀌므로 답한 지 이만큼 지나면 다시 묻는다 */
    private static final Period ASK_AGAIN_AFTER = Period.ofYears(1);

    private final SurveyQuestionRepository surveyQuestionRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final UserProfileRepository userProfileRepository;
    private final ServiceModeService serviceModeService;
    private final SurveyProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public SurveyDto.TodayResponse getToday(Long userId, String lang) {
        requireMatch(userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new));
        LocalDate surveyDate = surveyDate();
        if (surveyAnswerRepository.existsByUserIdAndSurveyDate(userId, surveyDate)) {
            return submitted(surveyDate);
        }
        return new SurveyDto.TodayResponse(false, nextOpensAt(surveyDate),
                todayQuestions(userId, surveyDate).stream().map(question -> SurveyDto.QuestionItem.of(question, lang)).toList());
    }

    /**
     * 하루 한 번 제출하고 고칠 수 없다.
     * 오늘의 질문과 다르면 409. 답하는 동안 관리자가 문항을 숨기거나 바꾼 것이므로 다시 조회하면 된다
     */
    @Transactional
    public SurveyDto.TodayResponse submit(Long userId, SurveyDto.SubmitRequest request) {
        requireMatch(userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new)); // 동시에 두 번 내면 뒤에 온 쪽이 기다린다
        Map<Long, SurveyDto.Answer> answers = new HashMap<>();
        request.answers().forEach(answer -> answers.put(answer.questionId(), answer));
        surveyQuestionRepository.lockForAnswer(answers.keySet());

        LocalDate surveyDate = surveyDate();
        if (surveyAnswerRepository.existsByUserIdAndSurveyDate(userId, surveyDate)) {
            throw new ConflictException(MemberErrorCode.SURVEY_ALREADY_SUBMITTED);
        }
        List<SurveyQuestionEntity> questions = todayQuestions(userId, surveyDate);
        boolean matches = questions.size() == request.answers().size()
                && questions.stream().allMatch(question -> fits(question, answers.get(question.getId())));
        if (!matches) {
            throw new ConflictException(MemberErrorCode.SURVEY_CHANGED);
        }
        // 다시 물은 문항은 예전 답을 새 답으로 바꾼다. 그 문항의 답은 회원마다 하나뿐이다
        Map<Long, SurveyAnswerEntity> previous = surveyAnswerRepository.findByUserIdAndQuestionIdIn(userId, answers.keySet()).stream()
                .collect(Collectors.toMap(SurveyAnswerEntity::getQuestionId, Function.identity()));
        previous.forEach((questionId, answer) -> answer.answerAgain(answers.get(questionId).choiceNo(), answers.get(questionId).text(), surveyDate));
        surveyAnswerRepository.saveAll(questions.stream().filter(question -> !previous.containsKey(question.getId()))
                .map(question -> SurveyAnswerEntity.create(userId, question.getId(), answers.get(question.getId()).choiceNo(),
                        answers.get(question.getId()).text(), surveyDate)).toList());
        return submitted(surveyDate);
    }

    /** 맞선에서 소개팅으로 바꾼 회원도 지난 답변은 볼 수 있다 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<SurveyDto.MyAnswer> getMyAnswers(Long userId, int page, int size, String lang) {
        return NovaPagingUtils.from(surveyAnswerRepository.findMine(userId, PageRequest.of(page, size)), row -> SurveyDto.MyAnswer.of(row, lang));
    }

    /**
     * 모든 회원에게 같은 순서로 묻는다. 그래야 두 회원이 함께 답한 문항이 많아 비교할 수 있다.
     * 새 문항이 모자라면 답한 지 1년이 지난 문항으로 채운다. 다시 답하기 전까지는 예전 답을 점수에 쓴다
     */
    private List<SurveyQuestionEntity> todayQuestions(Long userId, LocalDate surveyDate) {
        List<SurveyQuestionEntity> questions = new ArrayList<>(
                surveyQuestionRepository.findUnanswered(userId, YesNoCode.YES, Limit.of(properties.dailyCount())));
        int remaining = properties.dailyCount() - questions.size();
        if (remaining > 0) {
            questions.addAll(surveyQuestionRepository.findOutdated(userId, surveyDate.minus(ASK_AGAIN_AFTER), YesNoCode.YES, Limit.of(remaining)));
        }
        return questions;
    }

    /** 답의 모양이 문항 유형에 맞는지 */
    private static boolean fits(SurveyQuestionEntity question, SurveyDto.Answer answer) {
        if (answer == null) {
            return false;
        }
        return question.isText() ? answer.text() != null : answer.choiceNo() != null && answer.choiceNo() <= question.getChoices().size();
    }

    private void requireMatch(UserProfileEntity profile) {
        if (!profile.isDatingEnabled() || serviceModeService.resolve(profile.getBirthDate(), profile.getSelectedMode()) != ServiceModeCode.MATCH) {
            throw new ForbiddenException(MemberErrorCode.SURVEY_MATCH_ONLY);
        }
    }

    private SurveyDto.TodayResponse submitted(LocalDate surveyDate) {
        return new SurveyDto.TodayResponse(true, nextOpensAt(surveyDate), List.of());
    }

    /** 13시 전이면 어제 열린 설문이다 */
    private LocalDate surveyDate() {
        return LocalDateTime.now(clock.withZone(DAY_ZONE)).minusHours(OPENS_AT.getHour()).toLocalDate();
    }

    private LocalDateTime nextOpensAt(LocalDate surveyDate) {
        return surveyDate.plusDays(1).atTime(OPENS_AT).atZone(DAY_ZONE).withZoneSameInstant(clock.getZone()).toLocalDateTime();
    }
}
