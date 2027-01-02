package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.repository.SurveyAnswerRepository;
import com.nova.anonymousplanet.member.repository.SurveyQuestionRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : SurveyQuestionServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항 관리 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class SurveyQuestionServiceTest {

    private static final UserInfo ADMIN = operator(UserRoleCode.ADMIN);
    private static final UserInfo MANAGER = operator(UserRoleCode.MANAGER);

    private final SurveyQuestionRepository questions = mock(SurveyQuestionRepository.class);
    private final SurveyAnswerRepository answers = mock(SurveyAnswerRepository.class);
    private final SurveyQuestionService service = new SurveyQuestionService(questions, answers);
    private final MockHttpServletRequest httpRequest = new MockHttpServletRequest();

    @BeforeEach
    void setUp() {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(httpRequest));
        when(questions.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(9L, "operator", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static SurveyQuestionDto.Choice choice(String text, String textEn) {
        return new SurveyQuestionDto.Choice(text, textEn, " ", null);
    }

    private static SurveyQuestionDto.SaveRequest request(String question, SurveyQuestionDto.Choice... choices) {
        return new SurveyQuestionDto.SaveRequest(SurveyCategoryCode.LEISURE, question, "Question", null, null, List.of(choices), null, null, null, null, null);
    }

    private static final SurveyQuestionDto.SaveRequest VALID = request(" 질문 ", choice(" 집 ", "Home"), choice("산", "Mountain"));

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    /** 활동 기록에 남은 바꾸기 전/후 값 */
    private String changes() {
        return Collections.list(httpRequest.getAttributeNames()).stream().filter(name -> name.endsWith("CHANGES"))
                .map(name -> httpRequest.getAttribute(name).toString()).findFirst().orElse("");
    }

    @Test
    @DisplayName("등록: 앞뒤 빈칸을 지우고, 숨긴 상태로 마지막 순서보다 10 크게 넣는다")
    void create() {
        when(questions.findLastOrder()).thenReturn(0, 37);
        SurveyQuestionDto.QuestionResponse first = service.create(ADMIN, VALID);
        assertThat(first.sortOrder()).as("첫 문항").isEqualTo(10);
        assertThat(first.visible()).isFalse();
        assertThat(first.importance()).isEqualTo(2);
        assertThat(first.compare()).isEqualTo(SurveyCompareCode.SAME);
        assertThat(first.question()).isEqualTo("질문");
        assertThat(first.categoryName()).isEqualTo("여가와 취미");
        assertThat(first.choices()).containsExactly(new SurveyQuestionDto.Choice("집", "Home", null, null), new SurveyQuestionDto.Choice("산", "Mountain", null, null));
        assertThat(service.create(ADMIN, VALID).sortOrder()).isEqualTo(47);
    }

    @Test
    @DisplayName("같은 보기가 있으면 400이고 저장하지 않는다. 앞뒤 빈칸만 달라도 같은 보기다")
    void duplicatedChoices() {
        assertCode(() -> service.create(ADMIN, request("질문", choice("집", "Home"), choice(" 집 ", "House"))), MemberErrorCode.SURVEY_CHOICE_DUPLICATED);
        assertCode(() -> service.update(ADMIN, 7L, request("질문", choice("집", "Home"), choice("주택", "Home"))), MemberErrorCode.SURVEY_CHOICE_DUPLICATED);
        verify(questions, never()).save(any());
    }

    @Test
    @DisplayName("수정: 순서와 공개 여부는 그대로 두고 바꾸며, 바꾸기 전/후를 활동 기록에 남긴다")
    void update() {
        SurveyQuestionEntity question = SurveyQuestionEntity.create(VALID, 20);
        question.changeVisibility(true);
        when(questions.findById(7L)).thenReturn(Optional.of(question));
        when(questions.findForUpdate(7L)).thenReturn(Optional.of(question));

        SurveyQuestionDto.QuestionResponse updated = service.update(ADMIN, 7L, request("새 질문", choice("바다", "Sea"), choice("산", "Mountain")));
        assertThat(updated.question()).isEqualTo("새 질문");
        assertThat(updated.sortOrder()).isEqualTo(20);
        assertThat(updated.visible()).isTrue();
        assertThat(changes()).contains("집 / 산", "바다 / 산");

        assertThat(service.changeOrder(ADMIN, 7L, 15).sortOrder()).isEqualTo(15);
        assertThat(service.changeVisibility(ADMIN, 7L, false).visible()).isFalse();
        assertThat(changes()).contains("순서", "숨김");
    }

    @Test
    @DisplayName("답변한 회원이 있으면 수정은 409이고, 순서와 공개 여부는 바꿀 수 있다")
    void answeredQuestion() {
        SurveyQuestionEntity question = SurveyQuestionEntity.create(VALID, 20);
        when(questions.findById(any())).thenReturn(Optional.of(question));
        when(questions.findForUpdate(7L)).thenReturn(Optional.of(question));
        when(answers.existsByQuestionId(any())).thenReturn(true);

        assertCode(() -> service.update(ADMIN, 7L, request("새 질문", choice("바다", "Sea"), choice("산", "Mountain"))), MemberErrorCode.SURVEY_QUESTION_ANSWERED);
        assertThat(question.getQuestion()).isEqualTo("질문");
        assertThat(service.changeOrder(ADMIN, 7L, 15).sortOrder()).isEqualTo(15);
        assertThat(service.changeVisibility(ADMIN, 7L, true).visible()).isTrue();
        SurveyQuestionDto.QuestionResponse changed = service.changeMatching(ADMIN, 7L, new SurveyQuestionDto.MatchingRequest(3, SurveyCompareCode.CLOSE));
        assertThat(changed.importance()).isEqualTo(3);
        assertThat(changed.compare()).isEqualTo(SurveyCompareCode.CLOSE);
        assertThat(changes()).contains("중요도", "비교 방법");
        assertThat(service.getQuestion(7L).answered()).isTrue();
    }

    @Test
    @DisplayName("매니저가 바꾸려 하면 403, 없는 문항이면 404")
    void rejected() {
        assertCode(() -> service.create(MANAGER, VALID), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.update(MANAGER, 7L, VALID), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.changeOrder(MANAGER, 7L, 1), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.changeMatching(MANAGER, 7L, new SurveyQuestionDto.MatchingRequest(1, SurveyCompareCode.SAME)), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.changeVisibility(MANAGER, 7L, true), CommonErrorCode.AUTH_FORBIDDEN);
        assertCode(() -> service.getQuestion(7L), MemberErrorCode.SURVEY_QUESTION_NOT_FOUND);
        assertCode(() -> service.update(ADMIN, 7L, VALID), MemberErrorCode.SURVEY_QUESTION_NOT_FOUND);
        assertCode(() -> service.changeOrder(ADMIN, 7L, 1), MemberErrorCode.SURVEY_QUESTION_NOT_FOUND);
    }
}
