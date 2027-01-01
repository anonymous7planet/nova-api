package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.sample.region.Regions;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.nova.anonymousplanet.core.constant.YesNoCode;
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
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : PreferenceDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이상형 요청과 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public final class PreferenceDto {

    private PreferenceDto() {
    }

    /** 요청과 응답이 같은 모양이고, DB 에도 이 모양의 JSON 으로 저장한다. 이름을 바꾸면 저장된 값을 읽지 못한다 */
    @Schema(name = "Preference", description = "이상형. 화면에 보이는 항목은 모두 골라야 저장된다(소개팅은 연소득·결혼·가족 조건 제외). 나이만 꼭 지키고, 나머지는 많이 맞을수록 먼저 소개한다")
    public record Preference(
            @Min(value = 19, message = "{violation.preference.age.range}")
            @Max(value = 49, message = "{violation.preference.age.range}")
            @Schema(description = "최소 만 나이. 소개팅 19~30, 맞선 24~49", example = "25")
            Integer minAge,

            @Min(value = 19, message = "{violation.preference.age.range}")
            @Max(value = 49, message = "{violation.preference.age.range}")
            @Schema(description = "최대 만 나이. 소개팅 19~30, 맞선 24~49", example = "30")
            Integer maxAge,

            @Min(value = 140, message = "{violation.preference.height.range}")
            @Max(value = 200, message = "{violation.preference.height.range}")
            @Schema(description = "최소 키 (cm, 140~200, 5cm 단위)", example = "165")
            Integer minHeight,

            @Min(value = 140, message = "{violation.preference.height.range}")
            @Max(value = 200, message = "{violation.preference.height.range}")
            @Schema(description = "최대 키 (cm, 140~200, 5cm 단위)", example = "185")
            Integer maxHeight,

            @Size(max = 3, message = "{violation.preference.cities.size}")
            @Schema(description = "원하는 시/도 최대 3곳. 가입할 때 보내는 city 와 같은 값", example = "[\"서울\", \"경기\"]")
            List<@NotBlank(message = "{violation.city.required}") @Size(max = 50, message = "{violation.city.size}") String> cities,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 MBTI", example = "[\"INFP\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") MbtiCode> mbtis,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 혈액형", example = "[\"A+\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") BloodTypeCode> bloodTypes,

            @Size(max = 1, message = "{violation.preference.choice.single}")
            @Schema(description = "원하는 최종 학력 (하나만)", example = "[\"UNIVERSITY\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") EducationLevelCode> educationLevels,

            @Size(max = 1, message = "{violation.preference.choice.single}")
            @Schema(description = "원하는 직업군 (하나만)")
            List<@NotNull(message = "{violation.preference.choice.required}") JobCategoryCode> jobCategories,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 종교", example = "[\"NONE\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") ReligionCode> religions,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 체형")
            List<@NotNull(message = "{violation.preference.choice.required}") BodyTypeCode> bodyTypes,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 연소득 구간")
            List<@NotNull(message = "{violation.preference.choice.required}") IncomeRangeCode> incomeRanges,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 결혼 경험", example = "[\"SINGLE\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") MaritalStatusCode> maritalStatuses,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 희망 결혼 시기")
            List<@NotNull(message = "{violation.preference.choice.required}") MarriagePlanCode> marriagePlans,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 형제 관계", example = "[\"FIRST\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") SiblingOrderCode> siblingOrders,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 관심사. 하나라도 겹치면 맞는 것으로 본다", example = "[\"TRAVEL\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") HobbyCode> hobbies,

            @Schema(description = "흡연 여부. N 이면 담배를 피우지 않는 회원", example = "N")
            YesNoCode smoker,

            @Schema(description = "음주 여부. N 이면 술을 마시지 않는 회원", example = "N")
            YesNoCode drinker,

            @Schema(description = "자녀 유무. N 이면 자녀가 없는 회원", example = "N")
            YesNoCode hasChildren
    ) {
        public static final Preference NONE = new Preference(null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);

        /** 빈 목록과 null 은 같은 뜻이고, 같은 값은 한 번만 남긴다 */
        public Preference {
            cities = cities == null ? List.of() : cities.stream().map(city -> Regions.city(city)).distinct().toList();
            mbtis = distinct(mbtis);
            bloodTypes = distinct(bloodTypes);
            educationLevels = distinct(educationLevels);
            jobCategories = distinct(jobCategories);
            religions = distinct(religions);
            bodyTypes = distinct(bodyTypes);
            incomeRanges = distinct(incomeRanges);
            maritalStatuses = distinct(maritalStatuses);
            marriagePlans = distinct(marriagePlans);
            siblingOrders = distinct(siblingOrders);
            hobbies = distinct(hobbies);
        }

        @JsonIgnore
        @AssertTrue(message = "{violation.preference.range.order}")
        @Schema(hidden = true)
        public boolean isAgeOrdered() {
            return minAge == null || maxAge == null || minAge <= maxAge;
        }

        @JsonIgnore
        @AssertTrue(message = "{violation.preference.range.order}")
        @Schema(hidden = true)
        public boolean isHeightOrdered() {
            return minHeight == null || maxHeight == null || minHeight <= maxHeight;
        }

        @JsonIgnore
        @AssertTrue(message = "{violation.preference.height.step}")
        @Schema(hidden = true)
        public boolean isHeightStep() {
            return (minHeight == null || minHeight % 5 == 0) && (maxHeight == null || maxHeight % 5 == 0);
        }

        private static <T> List<T> distinct(List<T> values) {
            return values == null ? List.of() : values.stream().distinct().toList();
        }
    }

    /** 조회·저장 응답. 이상형 항목을 그대로 펼치고, 아직 정하지 않은 묶음을 덧붙인다 */
    @Schema(name = "PreferenceResponse")
    public record Response(
            @JsonUnwrapped Preference preference,
            @Schema(description = "아직 정하지 않은 묶음(빈 항목이나 고를 수 없는 값이 있음). 다 정했으면 빈 목록", example = "[\"basic\"]")
            List<String> undecidedGroups
    ) {
    }

    @Schema(name = "PreferencePatchRequest", description = "이상형을 묶음별로 수정. 보낸 묶음만 바뀌고, 보낸 묶음의 화면에 보이는 항목은 모두 담아야 한다")
    public record PatchRequest(
            @Valid @Schema(description = "나이·키·지역. 보내지 않으면 그대로 둔다") BasicGroup basic,
            @Valid @Schema(description = "관심사. 보내지 않으면 그대로 둔다") HobbyGroup hobby,
            @Valid @Schema(description = "외모·성향. 보내지 않으면 그대로 둔다") AppearanceGroup appearance,
            @Valid @Schema(description = "직업·소득·학력. 보내지 않으면 그대로 둔다") CareerGroup career,
            @Valid @Schema(description = "생활 습관. 보내지 않으면 그대로 둔다") LifestyleGroup lifestyle,
            @Valid @Schema(description = "결혼·가족. 보내지 않으면 그대로 둔다") FamilyGroup family
    ) {
        @JsonIgnore
        @AssertTrue(message = "{violation.group.required}")
        @Schema(hidden = true)
        public boolean isGroupPresent() {
            return basic != null || hobby != null || appearance != null || career != null || lifestyle != null || family != null;
        }

        /** 보낸 묶음 이름 */
        public List<String> groups() {
            Object[] sent = {basic, hobby, appearance, career, lifestyle, family};
            List<String> names = List.of("basic", "hobby", "appearance", "career", "lifestyle", "family");
            return java.util.stream.IntStream.range(0, sent.length).filter(i -> sent[i] != null).mapToObj(names::get).toList();
        }

        /** 지금 이상형에 보낸 묶음만 덮어쓴 값 */
        public Preference applyTo(Preference now) {
            return new Preference(
                    basic != null ? basic.minAge() : now.minAge(),
                    basic != null ? basic.maxAge() : now.maxAge(),
                    basic != null ? basic.minHeight() : now.minHeight(),
                    basic != null ? basic.maxHeight() : now.maxHeight(),
                    basic != null ? basic.cities() : now.cities(),
                    appearance != null ? appearance.mbtis() : now.mbtis(),
                    appearance != null ? appearance.bloodTypes() : now.bloodTypes(),
                    career != null ? career.educationLevels() : now.educationLevels(),
                    career != null ? career.jobCategories() : now.jobCategories(),
                    lifestyle != null ? lifestyle.religions() : now.religions(),
                    appearance != null ? appearance.bodyTypes() : now.bodyTypes(),
                    career != null ? career.incomeRanges() : now.incomeRanges(),
                    family != null ? family.maritalStatuses() : now.maritalStatuses(),
                    family != null ? family.marriagePlans() : now.marriagePlans(),
                    family != null ? family.siblingOrders() : now.siblingOrders(),
                    hobby != null ? hobby.hobbies() : now.hobbies(),
                    lifestyle != null ? lifestyle.smoker() : now.smoker(),
                    lifestyle != null ? lifestyle.drinker() : now.drinker(),
                    family != null ? family.hasChildren() : now.hasChildren());
        }
    }

    @Schema(name = "PreferenceBasicGroup", description = "이상형 나이·키·지역")
    public record BasicGroup(
            @Min(value = 19, message = "{violation.preference.age.range}")
            @Max(value = 49, message = "{violation.preference.age.range}")
            @Schema(description = "최소 만 나이. 소개팅 19~30, 맞선 24~49", example = "25")
            Integer minAge,

            @Min(value = 19, message = "{violation.preference.age.range}")
            @Max(value = 49, message = "{violation.preference.age.range}")
            @Schema(description = "최대 만 나이. 소개팅 19~30, 맞선 24~49", example = "30")
            Integer maxAge,

            @Min(value = 140, message = "{violation.preference.height.range}")
            @Max(value = 200, message = "{violation.preference.height.range}")
            @Schema(description = "최소 키 (cm, 140~200, 5cm 단위)", example = "165")
            Integer minHeight,

            @Min(value = 140, message = "{violation.preference.height.range}")
            @Max(value = 200, message = "{violation.preference.height.range}")
            @Schema(description = "최대 키 (cm, 140~200, 5cm 단위)", example = "185")
            Integer maxHeight,

            @Size(max = 3, message = "{violation.preference.cities.size}")
            @Schema(description = "원하는 시/도 최대 3곳. 가입할 때 보내는 city 와 같은 값", example = "[\"서울\", \"경기\"]")
            List<@NotBlank(message = "{violation.city.required}") @Size(max = 50, message = "{violation.city.size}") String> cities
    ) {
        @JsonIgnore
        @AssertTrue(message = "{violation.preference.range.order}")
        @Schema(hidden = true)
        public boolean isAgeOrdered() {
            return minAge == null || maxAge == null || minAge <= maxAge;
        }

        @JsonIgnore
        @AssertTrue(message = "{violation.preference.range.order}")
        @Schema(hidden = true)
        public boolean isHeightOrdered() {
            return minHeight == null || maxHeight == null || minHeight <= maxHeight;
        }

        @JsonIgnore
        @AssertTrue(message = "{violation.preference.height.step}")
        @Schema(hidden = true)
        public boolean isHeightStep() {
            return (minHeight == null || minHeight % 5 == 0) && (maxHeight == null || maxHeight % 5 == 0);
        }
    }

    @Schema(name = "PreferenceHobbyGroup", description = "이상형 관심사")
    public record HobbyGroup(
            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 관심사. 하나라도 겹치면 맞는 것으로 본다", example = "[\"TRAVEL\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") HobbyCode> hobbies
    ) {
    }

    @Schema(name = "PreferenceAppearanceGroup", description = "이상형 외모·성향")
    public record AppearanceGroup(
            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 체형")
            List<@NotNull(message = "{violation.preference.choice.required}") BodyTypeCode> bodyTypes,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 MBTI", example = "[\"INFP\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") MbtiCode> mbtis,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 혈액형", example = "[\"A+\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") BloodTypeCode> bloodTypes
    ) {
    }

    @Schema(name = "PreferenceCareerGroup", description = "이상형 직업·소득·학력")
    public record CareerGroup(
            @Size(max = 1, message = "{violation.preference.choice.single}")
            @Schema(description = "원하는 직업군 (하나만)")
            List<@NotNull(message = "{violation.preference.choice.required}") JobCategoryCode> jobCategories,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 연소득 구간")
            List<@NotNull(message = "{violation.preference.choice.required}") IncomeRangeCode> incomeRanges,

            @Size(max = 1, message = "{violation.preference.choice.single}")
            @Schema(description = "원하는 최종 학력 (하나만)", example = "[\"UNIVERSITY\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") EducationLevelCode> educationLevels
    ) {
    }

    @Schema(name = "PreferenceLifestyleGroup", description = "이상형 생활 습관")
    public record LifestyleGroup(
            @Schema(description = "흡연 여부. N 이면 담배를 피우지 않는 회원", example = "N")
            YesNoCode smoker,

            @Schema(description = "음주 여부. N 이면 술을 마시지 않는 회원", example = "N")
            YesNoCode drinker,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 종교", example = "[\"NONE\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") ReligionCode> religions
    ) {
    }

    @Schema(name = "PreferenceFamilyGroup", description = "이상형 결혼·가족")
    public record FamilyGroup(
            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 결혼 경험", example = "[\"SINGLE\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") MaritalStatusCode> maritalStatuses,

            @Schema(description = "자녀 유무. N 이면 자녀가 없는 회원", example = "N")
            YesNoCode hasChildren,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 희망 결혼 시기")
            List<@NotNull(message = "{violation.preference.choice.required}") MarriagePlanCode> marriagePlans,

            @Size(max = 30, message = "{violation.preference.choice.size}")
            @Schema(description = "원하는 형제 관계", example = "[\"FIRST\"]")
            List<@NotNull(message = "{violation.preference.choice.required}") SiblingOrderCode> siblingOrders
    ) {
    }
}
