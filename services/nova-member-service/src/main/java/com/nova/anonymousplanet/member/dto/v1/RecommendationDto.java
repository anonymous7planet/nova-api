package com.nova.anonymousplanet.member.dto.v1;

import java.math.BigDecimal;
import com.nova.anonymousplanet.member.constant.LastActiveCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : RecommendationDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 소개 응답. 실명·연락처·생년월일·구/군·학교·소득은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record RecommendationDto() {

    @Schema(description = "소개된 회원 카드")
    public record CardResponse(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "만 나이", example = "31") Integer age,
            @Schema(description = "사는 시/도", example = "서울") String city,
            @Schema(description = "대표 사진. 없으면 null") ProfileImageDto.ImageResponse mainImage,
            @Schema(description = "나와 겹치는 관심사 코드", example = "[\"TRAVEL\"]") List<HobbyCode> commonHobbies,
            @Schema(description = "잘 맞는 정도 (0~100). 성사 확률이 아니다", example = "82") Integer score,
            @Schema(description = "맞선 설문에서 생각이 비슷한 분류 (최대 3개, 비슷한 것부터). 없으면 빈 목록", example = "[\"MONEY\"]") List<SurveyCategoryCode> similarCategories,
            @Schema(description = "접속 표시 (TODAY: 오늘, WITHIN_3_DAYS: 3일 이내, WITHIN_WEEK: 1주일 이내). 더 오래됐으면 null", example = "TODAY") LastActiveCode lastActive
    ) {
    }

    @Schema(description = "맞선 회원끼리만 보는 항목. 입력하지 않은 항목은 null")
    public record MatchInfoResponse(
            @Schema(description = "연소득 구간 코드") IncomeRangeCode incomeRange,
            @Schema(description = "결혼 경험 코드", example = "SINGLE") MaritalStatusCode maritalStatus,
            @Schema(description = "자녀 유무 (Y/N)", example = "N") YesNoCode hasChildren,
            @Schema(description = "희망 결혼 시기 코드") MarriagePlanCode marriagePlan,
            @Schema(description = "형제 관계 코드", example = "FIRST") SiblingOrderCode siblingOrder
    ) {
        public static MatchInfoResponse from(UserProfileEntity p) {
            return new MatchInfoResponse(p.getIncomeRange(), p.getMaritalStatus(), p.getHasChildren(), p.getMarriagePlan(), p.getSiblingOrder());
        }
    }

    @Schema(description = "기본 정보 (본인 입력). 입력하지 않았거나 \"모름\"이면 null")
    public record BasicInfoResponse(
            @Schema(description = "키 (cm)", example = "175.5") BigDecimal height,
            @Schema(description = "체형 코드", example = "NORMAL") BodyTypeCode bodyType,
            @Schema(description = "MBTI 코드", example = "INTJ") MbtiCode mbti,
            @Schema(description = "혈액형 코드", example = "A+") BloodTypeCode bloodType,
            @Schema(description = "직업군 코드") JobCategoryCode jobCategory,
            @Schema(description = "흡연 여부 (Y/N)", example = "N") YesNoCode smoker,
            @Schema(description = "음주 여부 (Y/N)", example = "Y") YesNoCode drinker
    ) {
        public static BasicInfoResponse from(UserProfileEntity p) {
            return new BasicInfoResponse(p.getHeight(), p.getBodyType(), p.getMbti() == MbtiCode.NONE ? null : p.getMbti(),
                    p.getBloodType() == BloodTypeCode.UNKNOWN ? null : p.getBloodType(), p.getJobCategory(), p.getIsSmoker(), p.getIsDrinker());
        }
    }

    @Schema(description = "소개된 회원의 프로필")
    public record ProfileResponse(
            @Schema(description = "카드와 같은 기본 정보") CardResponse summary,
            @Schema(description = "사진 (노출 순서)") List<ProfileImageDto.ImageResponse> images,
            @Schema(description = "관심사 코드", example = "[\"TRAVEL\", \"MOVIE\"]") List<HobbyCode> hobbies,
            @Schema(description = "자기소개") List<MemberProfileDto.IntroductionRequest> introductions,
            @Schema(description = "최종 학력 코드 (본인 입력). 입력하지 않았으면 null", example = "UNIVERSITY") EducationLevelCode educationLevel,
            @Schema(description = "종교 코드 (본인 입력). 입력하지 않았으면 null", example = "NONE") ReligionCode religion,
            @Schema(description = "소득과 결혼·가족 (본인 입력). 나와 상대가 모두 맞선 회원일 때만 있고, 아니면 null") MatchInfoResponse matchInfo,
            @Schema(description = "특기 코드") List<SpecialtyCode> specialties,
            @Schema(description = "회사명. 본인이 공개했을 때만", example = "노바컴퍼니") String companyName,
            @Schema(description = "출신 유치원. 본인이 학교를 공개했을 때만") String kindergarten,
            @Schema(description = "출신 초등학교. 본인이 학교를 공개했을 때만") String elementarySchool,
            @Schema(description = "출신 중학교. 본인이 학교를 공개했을 때만") String middleSchool,
            @Schema(description = "출신 고등학교. 본인이 학교를 공개했을 때만") String highSchool,
            @Schema(description = "출신 대학교. 본인이 학교를 공개했을 때만") String university,
            @Schema(description = "출신 대학원. 본인이 학교를 공개했을 때만") String graduateSchool,
            @Schema(description = "대학교 전공. 본인이 학교를 공개했을 때만") String major,
            @Schema(description = "대학원 전공. 본인이 학교를 공개했을 때만") String graduateMajor,
            @Schema(description = "기본 정보") BasicInfoResponse basicInfo,
            @Schema(description = "내가 정한 이상형 조건 중 상대가 맞는 수. 정한 조건이 없으면 null", example = "3") Integer matchedConditions,
            @Schema(description = "최근 90일 동안 받은 소개팅·맞선 친구 요청에 답한 비율 (%). 5개보다 적으면 null", example = "80") Integer answerRate,
            @Schema(description = "소개팅 승인 심사(사진 확인)를 받았는지", example = "true") boolean photoReviewed,
            @Schema(description = "지금 이 회원에게 소개팅·맞선 친구 요청을 보낼 수 있는지. 보낼 수 없는 이유는 알려 주지 않는다", example = "true") boolean canRequest
    ) {
    }
}
