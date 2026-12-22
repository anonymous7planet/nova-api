package com.nova.anonymousplanet.auth.member.dto.v1.command;

import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1.command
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
            String drinkingType
    ) {}

    public record UserProfileImageCommand() {}
    public record UserIntroductionCommand() {}
}
