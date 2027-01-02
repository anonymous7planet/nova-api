package com.nova.anonymousplanet.member.service;

import org.springframework.data.domain.PageImpl;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.dto.v1.SurveyStatisticsDto;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyStatisticsService
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 맞선 설문의 문항별 답변 분포. 누가 무엇을 골랐는지는 알 수 없게 숫자만 센다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class SurveyStatisticsService {

    /** 답한 회원이 이보다 적으면 누가 골랐는지 짐작할 수 있어 보기별 수를 가린다 */
    static final int MIN_ANSWERS = 5;

    private final SurveyQuestionRepository surveyQuestionRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;

    /** 회원에게 묻는 순서대로. 탈퇴했지만 아직 지우지 않은 회원의 답도 센다 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<SurveyStatisticsDto.QuestionResponse> getQuestions(SurveyQuestionDto.SearchRequest request) {
        Page<SurveyQuestionEntity> questions = surveyQuestionRepository.search(request.category(), request.visibleCode(), request.type(),
                PageRequest.of(request.page(), request.size()));
        Map<Long, Map<Integer, Long>> counts = questions.isEmpty() ? Map.of()
                : surveyAnswerRepository.countChoices(questions.map(SurveyQuestionEntity::getId).getContent()).stream()
                .collect(Collectors.groupingBy(SurveyAnswerRepository.ChoiceCount::questionId,
                        Collectors.toMap(SurveyAnswerRepository.ChoiceCount::choiceNo, SurveyAnswerRepository.ChoiceCount::count)));
        return NovaPagingUtils.from(questions, question -> toResponse(question, counts.getOrDefault(question.getId(), Map.of())));
    }

    /** 이름 없는 주관식 답. 관리자 이상만. 5명보다 적게 답했으면 빈 목록이다 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<SurveyStatisticsDto.TextResponse> getTexts(UserInfo operator, Long questionId, int page, int size) {
        AdminPermissions.requireAdmin(operator);
        if (!surveyQuestionRepository.existsById(questionId)) {
            throw new NotFoundException(MemberErrorCode.SURVEY_QUESTION_NOT_FOUND).messageArgs(questionId);
        }
        PageRequest pageable = PageRequest.of(page, size);
        Page<String> texts = surveyAnswerRepository.findTexts(questionId, pageable);
        if (texts.getTotalElements() < MIN_ANSWERS) {
            texts = new PageImpl<>(List.of(), pageable, 0);
        }
        return NovaPagingUtils.from(texts, SurveyStatisticsDto.TextResponse::new);
    }

    private static SurveyStatisticsDto.QuestionResponse toResponse(SurveyQuestionEntity question, Map<Integer, Long> counts) {
        long answers = counts.values().stream().mapToLong(Long::longValue).sum();
        boolean hidden = answers < MIN_ANSWERS;
        List<SurveyQuestionDto.Choice> choices = question.getChoices();
        return new SurveyStatisticsDto.QuestionResponse(question.getId(), question.getCategory(), question.getCategory().getDesc(),
                question.getQuestion(), question.isVisible(), answers, hidden, question.getType(),
                IntStream.rangeClosed(1, choices.size()).mapToObj(no -> {
                    Long count = hidden ? null : counts.getOrDefault(no, 0L);
                    return new SurveyStatisticsDto.ChoiceResponse(no, choices.get(no - 1).text(), count,
                            hidden ? null : MatchingStatisticsService.rate(count, answers));
                }).toList());
    }
}
