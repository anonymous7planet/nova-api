package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.dto.v1.AdminMemberActivityDto;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.member.entity.UserIdealEntity;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserReportEntity;
import com.nova.anonymousplanet.member.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminMemberActivityService
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 상세의 활동 정보 모음. 채팅 내용은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class AdminMemberActivityService {

    private final UserProfileRepository userProfileRepository;
    private final AdminMemberService adminMemberService;
    private final UserIdealRepository userIdealRepository;
    private final MemberApplicationRepository applicationRepository;
    private final UserRecommendationRepository recommendationRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final UserBlockRepository blockRepository;
    private final UserReportRepository reportRepository;
    private final UserSanctionRepository sanctionRepository;
    private final InquiryRepository inquiryRepository;
    private final SurveyAnswerRepository surveyAnswerRepository;
    private final SurveyQuestionRepository surveyQuestionRepository;

    @Transactional(readOnly = true)
    public AdminMemberActivityDto.Response get(UserInfo operator, String userUuid) {
        UserProfileEntity profile = adminMemberService.findForDetail(operator, userUuid);
        Long userId = profile.getId();
        return new AdminMemberActivityDto.Response(
                userIdealRepository.findById(userId).map(UserIdealEntity::getPreference).orElse(PreferenceDto.Preference.NONE),
                profile.getUsedServiceMode() != null,
                applications(userId, ApplicationStageCode.SIGNUP),
                applications(userId, ApplicationStageCode.DATING),
                applications(userId, ApplicationStageCode.MATCH),
                new AdminMemberActivityDto.Counts(recommendationRepository.countByUserId(userId),
                        friendRequestRepository.countByRequesterUserId(userId), friendRequestRepository.countByReceiverUserId(userId),
                        friendRequestRepository.countFriends(userId, FriendRequestStatusCode.ACCEPTED), blockRepository.countByUserId(userId)),
                reports(reportRepository.findByReporterUserIdOrderByIdDesc(userId)),
                reports(reportRepository.findByReportedUserIdOrderByIdDesc(userId)),
                sanctionRepository.findByUserIdOrderByIdDesc(userId).stream()
                        .map(s -> new AdminMemberActivityDto.Sanction(s.getId(), s.getType(), s.getViolationCode(), s.getPoints(),
                                s.getStartedAt(), s.getEndsAt(), s.getCancelledAt()))
                        .toList(),
                inquiryRepository.findByUserIdOrderByIdDesc(userId, org.springframework.data.domain.Pageable.unpaged()).stream()
                        .map(i -> new AdminMemberActivityDto.Inquiry(i.getId(), i.getCategory(), i.getTitle(), i.getContent(),
                                i.getInquiredAt(), i.getAnswer(), i.getAnsweredAt()))
                        .toList(),
                operator.isAdminOrAbove() ? surveyAnswers(userId) : null);
    }

    private List<SignupApprovalDto.ApplicationResponse> applications(Long userId, ApplicationStageCode stage) {
        return applicationRepository.findByUserIdAndStageOrderByIdDesc(userId, stage).stream()
                .map(SignupApprovalDto.ApplicationResponse::from)
                .toList();
    }

    private static List<AdminMemberActivityDto.Report> reports(List<UserReportEntity> reports) {
        return reports.stream()
                .map(r -> new AdminMemberActivityDto.Report(r.getId(), r.getReasonCode(), r.getDescription(), r.getStatus(), r.getCreatedAt()))
                .toList();
    }

    private List<AdminMemberActivityDto.SurveyAnswer> surveyAnswers(Long userId) {
        var answers = surveyAnswerRepository.findByUserIdOrderByIdDesc(userId);
        Map<Long, SurveyQuestionEntity> questions = surveyQuestionRepository.findAllById(answers.stream().map(a -> a.getQuestionId()).toList()).stream()
                .collect(Collectors.toMap(SurveyQuestionEntity::getId, Function.identity()));
        return answers.stream()
                .map(a -> new AdminMemberActivityDto.SurveyAnswer(
                        questions.containsKey(a.getQuestionId()) ? questions.get(a.getQuestionId()).getQuestion() : null,
                        a.getChoiceNo(), choiceText(questions.get(a.getQuestionId()), a.getChoiceNo()), a.getAnswerText(), a.getSurveyDate()))
                .toList();
    }

    private static String choiceText(SurveyQuestionEntity question, Integer choiceNo) {
        return question == null || choiceNo == null || choiceNo > question.getChoices().size() ? null : question.getChoices().get(choiceNo - 1).text();
    }
}
