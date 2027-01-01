package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.sample.region.Regions;
import com.nova.anonymousplanet.sample.region.ValidRegion;
import com.nova.anonymousplanet.sample.region.RegionPair;
import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nova.anonymousplanet.member.dto.v1.AccountDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : MemberProfileDto
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 요청/응답 (예시 도메인). 본인인증 값(이름·휴대폰·CI·생년월일·성별)과 이메일은 바꿀 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      사는 곳과 닉네임을 뺀 항목을 비울 수 있게 함
 * ==============================================
 */
public record MemberProfileDto() {

    @Schema(name = "ProfilePatchRequest", description = "프로필을 묶음별로 수정. 보낸 묶음만 바뀌고, 보낸 묶음 안에서 뺀 항목은 비워진다")
    public record ProfilePatchRequest(
            @Valid @Schema(description = "기본 정보. 보내지 않으면 그대로 둔다") BasicGroup basic,
            @Valid @Schema(description = "관심사. 보내지 않으면 그대로 둔다") HobbyGroup hobby,
            @Valid @Schema(description = "자기소개. 보내지 않으면 그대로 둔다") IntroductionGroup introduction,
            @Valid @Schema(description = "외모·성향. 보내지 않으면 그대로 둔다") AppearanceGroup appearance,
            @Valid @Schema(description = "직업·소득. 보내지 않으면 그대로 둔다") JobGroup job,
            @Valid @Schema(description = "생활 습관. 보내지 않으면 그대로 둔다") LifestyleGroup lifestyle,
            @Valid @Schema(description = "학력. 보내지 않으면 그대로 둔다") EducationGroup education,
            @Valid @Schema(description = "결혼·가족. 보내지 않으면 그대로 둔다") FamilyGroup family
    ) {
        @JsonIgnore
        @AssertTrue(message = "{violation.group.required}")
        @Schema(hidden = true)
        public boolean isGroupPresent() {
            return basic != null || hobby != null || introduction != null || appearance != null || job != null || lifestyle != null || education != null || family != null;
        }
    }

    @Schema(name = "ProfileBasicGroup", description = "기본 정보. 모두 필수")
    @ValidRegion
    public record BasicGroup(
            @NotBlank(message = "{violation.nickname.required}")
            @Size(min = 2, max = 10, message = "{violation.nickname.size}")
            @Pattern(regexp = "^[가-힣a-zA-Z0-9]+$", message = "{violation.nickname.format}")
            @Schema(description = "닉네임. 2~10자, 한글·영문·숫자만. 다른 회원과 같을 수 없다 (지금 내 닉네임은 그대로 둘 수 있다)", example = "별빛여행자", requiredMode = Schema.RequiredMode.REQUIRED)
            String nickname,

            @NotBlank(message = "{violation.city.required}")
            @Schema(description = "거주 시/도", example = "서울", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.city.size}")
            String city,

            @NotBlank(message = "{violation.district.required}")
            @Schema(description = "거주 구/군", example = "강남구", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.district.size}")
            String district
    ) implements RegionPair {
        /** 긴 시·도 이름("서울특별시")도 받아 목록 이름으로 바꾼다 */
        public BasicGroup {
            city = Regions.city(city);
        }

    }

    @Schema(name = "ProfileHobbyGroup", description = "관심사")
    public record HobbyGroup(
            @Size(max = 5, message = "{violation.hobbies.size}")
            @Schema(description = "관심사 코드 최대 5개. 같은 값은 한 번만 저장한다", example = "[\"TRAVEL\", \"MOVIE\"]")
            List<@NotNull(message = "{violation.hobbies.required}") HobbyCode> hobbies,

            @Size(max = 3, message = "{violation.specialties.size}")
            @Schema(description = "특기 코드 최대 3개. 보내지 않으면(null) 그대로 둔다", example = "[\"COOKING\"]")
            List<@NotNull(message = "{violation.specialties.required}") SpecialtyCode> specialties
    ) {
    }

    @Schema(name = "ProfileIntroductionGroup", description = "자기소개")
    public record IntroductionGroup(
            @Size(max = 3, message = "{violation.introductions.size}")
            @Schema(description = "자기소개 최대 3개")
            List<@NotNull(message = "{violation.introductions.required}") @Valid IntroductionRequest> introductions
    ) {
    }

    @Schema(name = "ProfileAppearanceGroup", description = "외모·성향")
    public record AppearanceGroup(
            @DecimalMin(value = "50.0", message = "{violation.height.min}")
            @DecimalMax(value = "250.0", message = "{violation.height.max}")
            @Schema(description = "키 (cm, 50.0~250.0)", example = "175.5")
            BigDecimal height,

            @Schema(description = "체형 코드", example = "NORMAL")
            BodyTypeCode bodyType,

            @Schema(description = "MBTI 코드", example = "INTJ")
            MbtiCode mbti,

            @Schema(description = "혈액형 코드", example = "A+")
            BloodTypeCode bloodType
    ) {
    }

    @Schema(name = "ProfileJobGroup", description = "직업·소득")
    public record JobGroup(
            @Schema(description = "직업군 코드")
            JobCategoryCode jobCategory,

            @Schema(description = "상세 직업 또는 직장", example = "백엔드 개발자")
            @Size(max = 100, message = "{violation.jobDetail.size}")
            String jobDetail,

            @Schema(description = "연소득 구간 코드 (밝히지 않으려면 PRIVATE)", example = "FROM_50M_TO_70M")
            IncomeRangeCode incomeRange,

            @Schema(description = "회사명 (선택, 100자)", example = "노바컴퍼니")
            @Size(max = 100, message = "{violation.companyName.size}")
            String companyName,

            @Schema(description = "회사명을 다른 회원에게 보여 줄지 (Y/N, 기본 N). 회사명이 없으면 Y 불가", example = "N")
            YesNoCode companyPublic
    ) {
    }

    @Schema(name = "ProfileLifestyleGroup", description = "생활 습관")
    public record LifestyleGroup(
            @Schema(description = "흡연 여부 (Y/N)", example = "N")
            YesNoCode isSmoker,

            @Min(value = 0, message = "{violation.smokingAmount.min}")
            @Schema(description = "하루 흡연량 (개비, 선택)", example = "0")
            Integer smokingAmount,

            @Schema(description = "흡연 종류 (선택)")
            @Size(max = 50, message = "{violation.smokeType.size}")
            String smokeType,

            @Schema(description = "음주 여부 (Y/N)", example = "Y")
            YesNoCode isDrinker,

            @Min(value = 0, message = "{violation.drinkingAmount.min}")
            @Schema(description = "주량 (병, 선택)", example = "1.5")
            Double drinkingAmount,

            @Schema(description = "주종 (선택)", example = "소주")
            @Size(max = 50, message = "{violation.drinkingType.size}")
            String drinkingType,

            @Schema(description = "종교 코드")
            ReligionCode religion
    ) {
    }

    @Schema(name = "ProfileEducationGroup", description = "학력")
    public record EducationGroup(
            @Schema(description = "최종 학력 코드")
            EducationLevelCode educationLevel,

            @Schema(description = "출신 초등학교 (선택)", example = "서울초등학교")
            @Size(max = 100, message = "{violation.elementarySchool.size}")
            String elementarySchool,

            @Schema(description = "출신 중학교 (선택)", example = "서울중학교")
            @Size(max = 100, message = "{violation.middleSchool.size}")
            String middleSchool,

            @Schema(description = "출신 고등학교 (선택)", example = "서울고등학교")
            @Size(max = 100, message = "{violation.highSchool.size}")
            String highSchool,

            @Schema(description = "출신 대학교 (선택)", example = "서울대학교")
            @Size(max = 100, message = "{violation.university.size}")
            String university,

            @Schema(description = "전공 (선택)", example = "컴퓨터공학")
            @Size(max = 100, message = "{violation.major.size}")
            String major,

            @Schema(description = "출신 유치원 (선택)", example = "해님유치원")
            @Size(max = 100, message = "{violation.kindergarten.size}")
            String kindergarten,

            @Schema(description = "출신 대학원 (선택)", example = "서울대학교 대학원")
            @Size(max = 100, message = "{violation.graduateSchool.size}")
            String graduateSchool,

            @Schema(description = "대학원 전공 (선택)", example = "컴퓨터공학")
            @Size(max = 100, message = "{violation.graduateMajor.size}")
            String graduateMajor,

            @Schema(description = "유치원~대학원 이름을 다른 회원에게 보여 줄지 (Y/N, 기본 N)", example = "N")
            YesNoCode schoolPublic
    ) {
    }

    @Schema(name = "ProfileFamilyGroup", description = "결혼·가족")
    public record FamilyGroup(
            @Schema(description = "결혼 경험 코드 (SINGLE: 미혼, DIVORCED: 돌싱)", example = "SINGLE")
            MaritalStatusCode maritalStatus,

            @Schema(description = "자녀 유무 (Y/N)", example = "N")
            YesNoCode hasChildren,

            @Schema(description = "희망 결혼 시기 코드", example = "WITHIN_2Y")
            MarriagePlanCode marriagePlan,

            @Schema(description = "형제 관계 코드", example = "FIRST")
            SiblingOrderCode siblingOrder
    ) {
    }

    /**
     * 프로필 수정 요청. 사는 곳과 닉네임만 필수다 (전체 교체: 보내지 않은 항목은 비워진다)
     */
    @Schema(description = "프로필 수정 요청 (예시 도메인). 이름·휴대폰·생년월일·성별·이메일은 바꿀 수 없다")
    @ValidRegion
    public record ProfileUpdateRequest(
            @NotBlank(message = "{violation.city.required}")
            @Schema(description = "거주 시/도", example = "서울", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.city.size}")
            String city,

            @NotBlank(message = "{violation.district.required}")
            @Schema(description = "거주 구/군", example = "강남구", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.district.size}")
            String district,


            @NotBlank(message = "{violation.nickname.required}")
            @Size(min = 2, max = 10, message = "{violation.nickname.size}")
            @Pattern(regexp = "^[가-힣a-zA-Z0-9]+$", message = "{violation.nickname.format}")
            @Schema(description = "닉네임. 2~10자, 한글·영문·숫자만. 다른 회원과 같을 수 없다 (지금 내 닉네임은 그대로 둘 수 있다)", example = "별빛여행자", requiredMode = Schema.RequiredMode.REQUIRED)
            String nickname,

            @Schema(description = "MBTI 코드", example = "INTJ")
            MbtiCode mbti,

            @Schema(description = "혈액형 코드", example = "A+")
            BloodTypeCode bloodType,

            @DecimalMin(value = "50.0", message = "{violation.height.min}")
            @DecimalMax(value = "250.0", message = "{violation.height.max}")
            @Schema(description = "키 (cm, 50.0~250.0)", example = "175.5")
            BigDecimal height, // 175.5 형태로 전달받음

            // --- 학력 상세 정보 ---
            @Schema(description = "최종 학력 코드")
            EducationLevelCode educationLevel,

            @Schema(description = "출신 초등학교 (선택)", example = "서울초등학교")
            @Size(max = 100, message = "{violation.elementarySchool.size}")
            String elementarySchool,

            @Schema(description = "출신 중학교 (선택)", example = "서울중학교")
            @Size(max = 100, message = "{violation.middleSchool.size}")
            String middleSchool,

            @Schema(description = "출신 고등학교 (선택)", example = "서울고등학교")
            @Size(max = 100, message = "{violation.highSchool.size}")
            String highSchool,

            @Schema(description = "출신 대학교 (선택)", example = "서울대학교")
            @Size(max = 100, message = "{violation.university.size}")
            String university, // 대졸 이상이 아닐 수 있으므로 NotBlank 제외

            @Schema(description = "전공 (선택)", example = "컴퓨터공학")
            @Size(max = 100, message = "{violation.major.size}")
            String major,

            // --- 직업 및 종교 ---
            @Schema(description = "직업군 코드")
            JobCategoryCode jobCategory,

            @Schema(description = "상세 직업 또는 직장", example = "백엔드 개발자")
            @Size(max = 100, message = "{violation.jobDetail.size}")
            String jobDetail,

            @Schema(description = "종교 코드")
            ReligionCode religion,

            // --- 흡연 상세 ---
            @Schema(description = "흡연 여부 (Y/N)", example = "N")
            YesNoCode isSmoker,

            @Min(value = 0, message = "{violation.smokingAmount.min}")
            @Schema(description = "하루 흡연량 (개비, 선택)", example = "0")
            Integer smokingAmount,

            @Schema(description = "흡연 종류 (선택)")
            @Size(max = 50, message = "{violation.smokeType.size}")
            String smokeType,

            // --- 음주 상세 ---
            @Schema(description = "음주 여부 (Y/N)", example = "Y")
            YesNoCode isDrinker,

            @Min(value = 0, message = "{violation.drinkingAmount.min}")
            @Schema(description = "주량 (병, 선택)", example = "1.5")
            Double drinkingAmount,

            @Schema(description = "주종 (선택)", example = "소주")
            @Size(max = 50, message = "{violation.drinkingType.size}")
            String drinkingType,

            // --- 맞선 항목 ---
            @Schema(description = "체형 코드", example = "NORMAL")
            BodyTypeCode bodyType,

            @Schema(description = "연소득 구간 코드 (밝히지 않으려면 PRIVATE)", example = "FROM_50M_TO_70M")
            IncomeRangeCode incomeRange,

            @Schema(description = "결혼 경험 코드 (SINGLE: 미혼, DIVORCED: 돌싱)", example = "SINGLE")
            MaritalStatusCode maritalStatus,

            @Schema(description = "자녀 유무 (Y/N)", example = "N")
            YesNoCode hasChildren,

            @Schema(description = "희망 결혼 시기 코드", example = "WITHIN_2Y")
            MarriagePlanCode marriagePlan,

            @Schema(description = "형제 관계 코드", example = "FIRST")
            SiblingOrderCode siblingOrder,

            @Size(max = 5, message = "{violation.hobbies.size}")
            @Schema(description = "관심사 코드 최대 5개. 같은 값은 한 번만 저장한다", example = "[\"TRAVEL\", \"MOVIE\"]")
            List<@NotNull(message = "{violation.hobbies.required}") HobbyCode> hobbies,

            @Size(max = 3, message = "{violation.introductions.size}")
            @Schema(description = "자기소개 최대 3개")
            List<@NotNull(message = "{violation.introductions.required}") @Valid IntroductionRequest> introductions,

            @Schema(description = "회사명 (선택, 100자)", example = "노바컴퍼니")
            @Size(max = 100, message = "{violation.companyName.size}")
            String companyName,

            @Schema(description = "회사명을 다른 회원에게 보여 줄지 (Y/N, 기본 N). 회사명이 없으면 Y 불가", example = "N")
            YesNoCode companyPublic,

            @Schema(description = "출신 유치원 (선택)", example = "해님유치원")
            @Size(max = 100, message = "{violation.kindergarten.size}")
            String kindergarten,

            @Schema(description = "출신 대학원 (선택)", example = "서울대학교 대학원")
            @Size(max = 100, message = "{violation.graduateSchool.size}")
            String graduateSchool,

            @Schema(description = "대학원 전공 (선택)", example = "컴퓨터공학")
            @Size(max = 100, message = "{violation.graduateMajor.size}")
            String graduateMajor,

            @Schema(description = "유치원~대학원 이름을 다른 회원에게 보여 줄지 (Y/N, 기본 N)", example = "N")
            YesNoCode schoolPublic,

            @Size(max = 3, message = "{violation.specialties.size}")
            @Schema(description = "특기 코드 최대 3개. 보내지 않으면(null) 그대로 둔다", example = "[\"COOKING\"]")
            List<@NotNull(message = "{violation.specialties.required}") SpecialtyCode> specialties
    ) implements RegionPair {
        /** 긴 시·도 이름("서울특별시")도 받아 목록 이름으로 바꾼다 */
        public ProfileUpdateRequest {
            city = Regions.city(city);
        }

        /** 프로필 값. 생년월일·성별은 바꾸지 않으므로 지금 값을 그대로 넣는다 */
        public MemberCommand.UserProfileCommand toProfileCommand(GenderCode gender, LocalDate birthDate) {
            return new MemberCommand.UserProfileCommand(
                    nickname, gender, birthDate, height, mbti, bloodType,
                    educationLevel, elementarySchool, middleSchool, highSchool, university, major,
                    jobCategory, jobDetail, religion,
                    isSmoker, smokingAmount != null ? smokingAmount : 0, smokeType,
                    isDrinker, drinkingAmount != null ? drinkingAmount : 0.0, drinkingType,
                    bodyType, incomeRange, maritalStatus, hasChildren, marriagePlan, siblingOrder,
                    companyName, companyPublic, kindergarten, graduateSchool, graduateMajor, schoolPublic
            );
        }

        /** 자기소개. 앞뒤 공백을 지운다 */
        public List<MemberCommand.UserIntroductionCommand> toIntroductionsCommand() {
            List<MemberCommand.UserIntroductionCommand> result = new ArrayList<>();
            for (MemberProfileDto.IntroductionRequest introduction : introductions == null ? List.<MemberProfileDto.IntroductionRequest>of() : introductions) {
                result.add(new MemberCommand.UserIntroductionCommand(introduction.title().trim(), introduction.content().trim()));
            }
            return result;
        }

        /** 관심사. 같은 값은 한 번만 남긴다 (보낸 순서 유지) */
        public List<HobbyCode> toHobbies() {
            return hobbies == null ? List.of() : List.copyOf(new LinkedHashSet<>(hobbies));
        }
    }

    /**
     * 내 정보 (수정 화면용)
     */
    @Schema(description = "내 정보 (예시 도메인). 계정 정보 + 프로필 + 관심사 + 자기소개")
    public record MyInfoResponse(
            @Schema(description = "계정 정보 (이메일, 이름, 휴대폰, 사는 곳, 약관 동의)")
            AccountDto.AccountResponse account,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "생년월일 (바꿀 수 없음)", example = "1990-01-01") LocalDate birthDate,
            @Schema(description = "성별 코드 (바꿀 수 없음)", example = "M") GenderCode gender,
            @Schema(description = "키 (cm)", example = "175.5") BigDecimal height,
            @Schema(description = "MBTI 코드", example = "INTJ") MbtiCode mbti,
            @Schema(description = "혈액형 코드", example = "A+") BloodTypeCode bloodType,
            @Schema(description = "최종 학력 코드") EducationLevelCode educationLevel,
            @Schema(description = "출신 초등학교") String elementarySchool,
            @Schema(description = "출신 중학교") String middleSchool,
            @Schema(description = "출신 고등학교") String highSchool,
            @Schema(description = "출신 대학교") String university,
            @Schema(description = "전공") String major,
            @Schema(description = "직업군 코드") JobCategoryCode jobCategory,
            @Schema(description = "상세 직업 또는 직장") String jobDetail,
            @Schema(description = "종교 코드") ReligionCode religion,
            @Schema(description = "흡연 여부 (Y/N)") YesNoCode isSmoker,
            @Schema(description = "하루 흡연량 (개비)") Integer smokingAmount,
            @Schema(description = "흡연 종류") String smokeType,
            @Schema(description = "음주 여부 (Y/N)") YesNoCode isDrinker,
            @Schema(description = "주량 (병)") Double drinkingAmount,
            @Schema(description = "주종") String drinkingType,
            @Schema(description = "체형 코드") BodyTypeCode bodyType,
            @Schema(description = "연소득 구간 코드") IncomeRangeCode incomeRange,
            @Schema(description = "결혼 경험 코드") MaritalStatusCode maritalStatus,
            @Schema(description = "자녀 유무 (Y/N)") YesNoCode hasChildren,
            @Schema(description = "희망 결혼 시기 코드") MarriagePlanCode marriagePlan,
            @Schema(description = "형제 관계 코드") SiblingOrderCode siblingOrder,
            @Schema(description = "관심사 코드") List<HobbyCode> hobbies,
            @Schema(description = "자기소개") List<MemberProfileDto.IntroductionRequest> introductions,
            @Schema(description = "회사명") String companyName,
            @Schema(description = "회사명 공개 (Y/N)") YesNoCode companyPublic,
            @Schema(description = "출신 유치원") String kindergarten,
            @Schema(description = "출신 대학원") String graduateSchool,
            @Schema(description = "대학원 전공") String graduateMajor,
            @Schema(description = "유치원~대학원 공개 (Y/N)") YesNoCode schoolPublic,
            @Schema(description = "특기 코드") List<SpecialtyCode> specialties,
            @Schema(description = "저장된 사는 곳이 목록에 없어 다시 골라야 하는지", example = "false") boolean regionRequired
    ) {
        public static MyInfoResponse of(AccountDto.AccountResponse account, UserProfileEntity p,
                                        List<HobbyCode> hobbies, List<MemberProfileDto.IntroductionRequest> introductions,
                                        List<SpecialtyCode> specialties) {
            return new MyInfoResponse(account, p.getNickname(), p.getBirthDate(), p.getGender(), p.getHeight(), p.getMbti(), p.getBloodType(),
                    p.getEducationLevel(), p.getElementarySchool(), p.getMiddleSchool(), p.getHighSchool(), p.getUniversity(), p.getMajor(),
                    p.getJobCategory(), p.getJobDetail(), p.getReligion(),
                    p.getIsSmoker(), p.getSmokingAmount(), p.getSmokeType(), p.getIsDrinker(), p.getDrinkingAmount(), p.getDrinkingType(),
                    p.getBodyType(), p.getIncomeRange(), p.getMaritalStatus(), p.getHasChildren(), p.getMarriagePlan(), p.getSiblingOrder(),
                    hobbies, introductions,
                    p.getCompanyName(), p.getCompanyPublic(), p.getKindergarten(), p.getGraduateSchool(), p.getGraduateMajor(), p.getSchoolPublic(),
                    specialties,
                    !Regions.contains(account.city(), account.district()));
        }
    }

    @Schema(description = "프로필 만들기 요청")
    public record ProfileCreateRequest(
            @NotBlank(message = "{violation.nickname.required}")
            @Size(min = 2, max = 10, message = "{violation.nickname.size}")
            @Pattern(regexp = "^[가-힣a-zA-Z0-9]+$", message = "{violation.nickname.format}")
            @Schema(description = "닉네임. 2~10자, 한글·영문·숫자만. 다른 회원과 같을 수 없다", example = "별빛여행자", requiredMode = Schema.RequiredMode.REQUIRED)
            String nickname,

            @NotNull(message = "{violation.photos.count}")
            @Size(min = 3, max = 5, message = "{violation.photos.count}")
            @Schema(description = "프로필 사진 3~5장 (JPEG·PNG, 장당 10MB 까지). 첫 장이 대표 사진", requiredMode = Schema.RequiredMode.REQUIRED)
            List<MultipartFile> photos,

            @Size(max = 5, message = "{violation.hobbies.size}")
            @Schema(description = "관심사 코드 최대 5개 (선택). 같은 값은 한 번만 저장한다", example = "[\"TRAVEL\", \"MOVIE\"]")
            List<@NotNull(message = "{violation.hobbies.required}") HobbyCode> hobbies
    ) {

        /** 관심사. 같은 값은 한 번만 남긴다 (보낸 순서 유지) */
        public List<HobbyCode> toHobbies() {
            return hobbies == null ? List.of() : List.copyOf(new LinkedHashSet<>(hobbies));
        }
    }

    /**
     * 자기소개 한 개
     */
    @Schema(description = "자기소개 (예시 도메인)")
    public record IntroductionRequest(
            @NotBlank(message = "{violation.introductionTitle.required}")
            @Size(max = 100, message = "{violation.introductionTitle.size}")
            @Schema(description = "제목 (최대 100자)", example = "주말에는 이렇게 지내요", requiredMode = Schema.RequiredMode.REQUIRED)
            String title,

            @NotBlank(message = "{violation.introductionContent.required}")
            @Size(max = 1000, message = "{violation.introductionContent.size}")
            @Schema(description = "내용 (최대 1000자)", example = "산책하고 카페에서 책을 읽어요.", requiredMode = Schema.RequiredMode.REQUIRED)
            String content
    ) {}
}
