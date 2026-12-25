package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import jakarta.persistence.Column;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 예시 회원의 서비스 모드(친구 → 맞선 신청 → 맞선) 단위 테스트 */
class UserProfileEntityTest {

    @Test
    @DisplayName("승인되면 친구 모드로 시작하고, 신청과 승인을 거쳐 맞선 모드가 된다")
    void modeFlow() {
        UserProfileEntity profile = new UserProfileEntity();

        profile.waitForApproval();
        assertThat(profile.getServiceMode()).isEqualTo(ServiceModeCode.NONE);
        profile.approve(ServiceModeCode.FRIEND);
        assertThat(profile.getServiceMode()).isEqualTo(ServiceModeCode.FRIEND);
        profile.applyForMatchMode();
        assertThat(profile.getServiceMode()).isEqualTo(ServiceModeCode.MATCH_PENDING);
        profile.approveMatchMode();
        assertThat(profile.getServiceMode()).isEqualTo(ServiceModeCode.MATCH);
    }

    @Test
    @DisplayName("친구 모드가 아니면 맞선 모드를 신청할 수 없다")
    void applyOnlyFromFriend() {
        UserProfileEntity profile = new UserProfileEntity();
        profile.approveMatchMode();

        profile.applyForMatchMode();

        assertThat(profile.getServiceMode()).isEqualTo(ServiceModeCode.MATCH);
    }

    @Test
    @DisplayName("모든 서비스 모드 코드가 DB 칸 길이 안에 들어간다")
    void codesFitColumn() throws NoSuchFieldException {
        int length = UserProfileEntity.class.getDeclaredField("serviceMode").getAnnotation(Column.class).length();

        assertThat(ServiceModeCode.values()).allSatisfy(mode -> assertThat(mode.getCode()).hasSizeLessThanOrEqualTo(length));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"bodyType", "incomeRange", "maritalStatus", "hasChildren", "marriagePlan", "siblingOrder"})
    @DisplayName("맞선 항목 코드는 모두 DB 칸 길이 안에 들어간다")
    void matchCodesFitColumn(String field) throws NoSuchFieldException {
        var declared = UserProfileEntity.class.getDeclaredField(field);
        int length = declared.getAnnotation(Column.class).length();

        assertThat(declared.getType().getEnumConstants())
                .allSatisfy(code -> assertThat(((BaseEnum<?>) code).getCode().toString()).hasSizeLessThanOrEqualTo(length));
    }
}
