package com.nova.anonymousplanet.member.dto.v1.command;

import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1.command
 * fileName : MemberCommand
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 예시 회원 항목(프로필·사진·자기소개)을 저장할 때 쓰는 값
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public record MemberCommand() {

    public record UserProfileCommand(
            String nickname,
            GenderCode gender,
            LocalDate birthDate,
            BigDecimal height,
            MbtiCode mbti,
            BloodTypeCode bloodType,

            // 학력 관련
            EducationLevelCode educationLevel,
            String elementarySchool,
            String middleSchool,
            String highSchool,
            String university,
            String major,

            // 직업 및 종교
            JobCategoryCode jobCategory,
            String jobDetail,
            ReligionCode religion,

            // 음주/흡연
            YesNoCode isSmoker,
            Integer smokingAmount,
            String smokeType,
            YesNoCode isDrinker,
            Double drinkingAmount,
            String drinkingType,

            // 맞선 항목
            BodyTypeCode bodyType,
            IncomeRangeCode incomeRange,
            MaritalStatusCode maritalStatus,
            YesNoCode hasChildren,
            MarriagePlanCode marriagePlan,
            SiblingOrderCode siblingOrder,

            // 공개를 고르는 항목
            String companyName,
            YesNoCode companyPublic,
            String kindergarten,
            String graduateSchool,
            String graduateMajor,
            YesNoCode schoolPublic
    ) {
        /** 가입할 때 받는 값만 있는 프로필. 나머지는 회원이 나중에 채운다 */
        public static UserProfileCommand basic(String nickname, GenderCode gender, LocalDate birthDate) {
            return new UserProfileCommand(nickname, gender, birthDate, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null);
        }
    }

    public record UserProfileImageCommand() {}
    /** 자기소개 한 개 (제목·내용) */
    public record UserIntroductionCommand(String title, String content) {}
}
