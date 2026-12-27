package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.auth.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : PreferenceMatch
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 이상형 조건 중 상대에게 맞는 것이 몇 개인지 센다. 나이는 후보를 찾을 때 이미 지켰으므로 세지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      MBTI·혈액형 "모름"은 맞는 것으로 세지 않음
 * ==============================================
 */
final class PreferenceMatch {

    private PreferenceMatch() {
    }

    /**
     * 정하지 않은 조건과, 상대가 값을 입력하지 않았거나 "모름"인 조건은 세지 않는다.
     * 연 소득과 결혼·가족 조건은 맞선에서만 센다. 맞선에서 소개팅으로 돌아온 회원은 이 조건을 화면에서 볼 수 없다. 저장된 값은 지우지 않으므로 맞선으로 돌아가면 다시 센다
     *
     * @param mode 소개받는 회원의 서비스
     */
    static int count(ServiceModeCode mode, PreferenceDto.Preference wanted, UserProfileEntity target, Set<HobbyCode> targetHobbies, String targetCity) {
        boolean match = mode == ServiceModeCode.MATCH;
        return (int) Stream.of(
                heightMatches(wanted, target.getHeight()),
                contains(wanted.cities(), targetCity),
                target.getMbti() != MbtiCode.NONE && contains(wanted.mbtis(), target.getMbti()),
                target.getBloodType() != BloodTypeCode.UNKNOWN && contains(wanted.bloodTypes(), target.getBloodType()),
                contains(wanted.educationLevels(), target.getEducationLevel()),
                contains(wanted.jobCategories(), target.getJobCategory()),
                contains(wanted.religions(), target.getReligion()),
                contains(wanted.bodyTypes(), target.getBodyType()),
                match && contains(wanted.incomeRanges(), target.getIncomeRange()),
                match && contains(wanted.maritalStatuses(), target.getMaritalStatus()),
                match && contains(wanted.marriagePlans(), target.getMarriagePlan()),
                match && contains(wanted.siblingOrders(), target.getSiblingOrder()),
                wanted.hobbies().stream().anyMatch(targetHobbies::contains),
                same(wanted.smoker(), target.getIsSmoker()),
                same(wanted.drinker(), target.getIsDrinker()),
                match && same(wanted.hasChildren(), target.getHasChildren())
        ).filter(matched -> matched).count();
    }

    /** 최대 175 이면 175.9 까지 맞는 것으로 본다 */
    private static boolean heightMatches(PreferenceDto.Preference wanted, BigDecimal height) {
        if (height == null || (wanted.minHeight() == null && wanted.maxHeight() == null)) {
            return false;
        }
        return (wanted.minHeight() == null || height.intValue() >= wanted.minHeight())
                && (wanted.maxHeight() == null || height.intValue() <= wanted.maxHeight());
    }

    private static <T> boolean contains(List<T> wanted, T value) {
        return value != null && wanted.contains(value);
    }

    private static boolean same(Object wanted, Object value) {
        return wanted != null && wanted == value;
    }
}
