package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyQuestionService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항 관리. 조회는 매니저 이상, 바꾸는 것은 관리자 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class SurveyQuestionService {

    /** 새 문항은 맨 뒤에 넣는다. 사이에 다른 문항을 끼울 수 있게 띄워 둔다 */
    static final int ORDER_STEP = 10;

    private final SurveyQuestionRepository surveyQuestionRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;

    @Transactional(readOnly = true)
    public NovaPagingResponse<SurveyQuestionDto.QuestionResponse> getQuestions(SurveyQuestionDto.SearchRequest request) {
        Page<SurveyQuestionEntity> questions = surveyQuestionRepository.search(request.category(), request.visibleCode(), request.type(),
                PageRequest.of(request.page(), request.size()));
        Set<Long> answered = questions.isEmpty() ? Set.of()
                : surveyAnswerRepository.findAnsweredQuestionIds(questions.map(SurveyQuestionEntity::getId).getContent());
        return NovaPagingUtils.from(questions, question -> SurveyQuestionDto.QuestionResponse.of(question, answered.contains(question.getId())));
    }

    @Transactional(readOnly = true)
    public SurveyQuestionDto.QuestionResponse getQuestion(Long questionId) {
        return toResponse(find(questionId));
    }

    /** 숨긴 상태로 맨 뒤에 등록한다 */
    @Transactional
    public SurveyQuestionDto.QuestionResponse create(UserInfo operator, SurveyQuestionDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        requireDistinctChoices(request.choices());
        SurveyQuestionEntity question = surveyQuestionRepository.save(
                SurveyQuestionEntity.create(request, surveyQuestionRepository.findLastOrder() + ORDER_STEP));
        AdminActivityContext.target(String.valueOf(question.getId()));
        AdminActivityContext.change("질문", null, question.getQuestion());
        return SurveyQuestionDto.QuestionResponse.of(question, false);
    }

    /** 답변한 회원이 있으면 고칠 수 없다. 지난 답변의 뜻이 바뀌기 때문이다. 숨기고 새로 등록한다 */
    @Transactional
    public SurveyQuestionDto.QuestionResponse update(UserInfo operator, Long questionId, SurveyQuestionDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        requireDistinctChoices(request.choices());
        SurveyQuestionEntity question = surveyQuestionRepository.findForUpdate(questionId).orElseThrow(() -> notFound(questionId));
        if (surveyAnswerRepository.existsByQuestionId(questionId)) {
            throw new ConflictException(MemberErrorCode.SURVEY_QUESTION_ANSWERED);
        }
        AdminActivityContext.change("분류", question.getCategory().getDesc(), request.category().getDesc());
        AdminActivityContext.change("질문", question.getQuestion(), request.question());
        AdminActivityContext.change("유형", question.getType().getDesc(), request.type().getDesc());
        AdminActivityContext.change("보기", text(question.getChoices()), text(request.choices()));
        question.update(request);
        return toResponse(question);
    }

    @Transactional
    public SurveyQuestionDto.QuestionResponse changeOrder(UserInfo operator, Long questionId, int sortOrder) {
        AdminPermissions.requireAdmin(operator);
        SurveyQuestionEntity question = find(questionId);
        AdminActivityContext.change("순서", String.valueOf(question.getSortOrder()), String.valueOf(sortOrder));
        question.changeOrder(sortOrder);
        return toResponse(question);
    }

    /** 답변의 뜻은 바뀌지 않으므로 답변한 회원이 있어도 바꿀 수 있다. 다음 소개부터 반영된다 */
    @Transactional
    public SurveyQuestionDto.QuestionResponse changeMatching(UserInfo operator, Long questionId, SurveyQuestionDto.MatchingRequest request) {
        AdminPermissions.requireAdmin(operator);
        SurveyQuestionEntity question = find(questionId);
        AdminActivityContext.change("중요도", String.valueOf(question.getImportance()), String.valueOf(request.importance()));
        AdminActivityContext.change("비교 방법", question.getCompare().getDesc(), request.compare().getDesc());
        question.changeMatching(request.importance(), request.compare());
        return toResponse(question);
    }

    @Transactional
    public SurveyQuestionDto.QuestionResponse changeVisibility(UserInfo operator, Long questionId, boolean visible) {
        AdminPermissions.requireAdmin(operator);
        SurveyQuestionEntity question = find(questionId);
        AdminActivityContext.change("상태", question.isVisible() ? "공개" : "숨김", visible ? "공개" : "숨김");
        question.changeVisibility(visible);
        return toResponse(question);
    }

    /** 같은 보기가 둘이면 무엇을 골랐는지 비교할 수 없다 */
    private static void requireDistinctChoices(List<SurveyQuestionDto.Choice> choices) {
        if (hasDuplicate(choices, SurveyQuestionDto.Choice::text) || hasDuplicate(choices, SurveyQuestionDto.Choice::textEn)) {
            throw new BadRequestException(MemberErrorCode.SURVEY_CHOICE_DUPLICATED);
        }
    }

    private static boolean hasDuplicate(List<SurveyQuestionDto.Choice> choices, Function<SurveyQuestionDto.Choice, String> text) {
        return choices.stream().map(text).distinct().count() < choices.size();
    }

    private static String text(List<SurveyQuestionDto.Choice> choices) {
        return choices.stream().map(SurveyQuestionDto.Choice::text).collect(Collectors.joining(" / "));
    }

    private SurveyQuestionEntity find(Long questionId) {
        return surveyQuestionRepository.findById(questionId).orElseThrow(() -> notFound(questionId));
    }

    private SurveyQuestionDto.QuestionResponse toResponse(SurveyQuestionEntity question) {
        return SurveyQuestionDto.QuestionResponse.of(question, surveyAnswerRepository.existsByQuestionId(question.getId()));
    }

    private static RuntimeException notFound(Long questionId) {
        return new NotFoundException(MemberErrorCode.SURVEY_QUESTION_NOT_FOUND).messageArgs(questionId);
    }
}
