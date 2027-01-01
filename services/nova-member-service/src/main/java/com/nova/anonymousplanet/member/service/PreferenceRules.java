package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.member.dto.v1.PreferenceDto.Preference;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : PreferenceRules
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 이상형 묶음을 다 정했는지 판단한다. 소개팅은 연소득·결혼·가족 조건을 화면에서 숨기므로 보지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
final class PreferenceRules {

    static final List<String> GROUPS = List.of("basic", "hobby", "appearance", "career", "lifestyle", "family");

    private PreferenceRules() {
    }

    /** 아직 정하지 않은 묶음 */
    static List<String> undecided(ServiceModeCode mode, Preference preference) {
        return GROUPS.stream().filter(group -> !decided(group, mode, preference)).toList();
    }

    /** 저장하려는 묶음에 빈 항목이 있거나 나이가 서비스 범위를 벗어나면 400 */
    static void check(ServiceModeCode mode, Preference preference, List<String> groups) {
        if (groups.contains("basic") && preference.minAge() != null && preference.maxAge() != null && !ageAllowed(mode, preference)) {
            throw new BadRequestException(MemberErrorCode.PREFERENCE_AGE_RANGE).messageArgs(minAge(mode), maxAge(mode));
        }
        List<String> missing = groups.stream().filter(group -> !decided(group, mode, preference)).toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException(MemberErrorCode.PREFERENCE_INCOMPLETE).messageArgs(String.join(", ", missing));
        }
    }

    private static boolean decided(String group, ServiceModeCode mode, Preference p) {
        boolean match = mode == ServiceModeCode.MATCH;
        return switch (group) {
            case "basic" -> filled(p.minAge(), p.maxAge(), p.minHeight(), p.maxHeight(), p.cities()) && ageAllowed(mode, p)
                    && heightAllowed(p.minHeight()) && heightAllowed(p.maxHeight());
            case "hobby" -> filled(p.hobbies());
            case "appearance" -> filled(p.bodyTypes(), p.mbtis(), p.bloodTypes());
            case "career" -> filled(p.jobCategories(), p.educationLevels()) && (!match || filled(p.incomeRanges()));
            case "lifestyle" -> filled(p.smoker(), p.drinker(), p.religions());
            case "family" -> !match || filled(p.maritalStatuses(), p.hasChildren(), p.marriagePlans(), p.siblingOrders());
            default -> throw new IllegalArgumentException(group);
        };
    }

    private static boolean filled(Object... values) {
        return Arrays.stream(values).noneMatch(value -> value == null || (value instanceof List<?> list && list.isEmpty()));
    }

    private static boolean ageAllowed(ServiceModeCode mode, Preference p) {
        return Stream.of(p.minAge(), p.maxAge()).allMatch(age -> age != null && age >= minAge(mode) && age <= maxAge(mode));
    }

    /** 예전 규칙(50~250cm, 1cm 단위)으로 저장한 값은 다시 고르게 한다 */
    private static boolean heightAllowed(Integer height) {
        return height >= 140 && height <= 200 && height % 5 == 0;
    }

    private static int minAge(ServiceModeCode mode) {
        return mode == ServiceModeCode.MATCH ? 24 : 19;
    }

    private static int maxAge(ServiceModeCode mode) {
        return mode == ServiceModeCode.MATCH ? 49 : 30;
    }
}
