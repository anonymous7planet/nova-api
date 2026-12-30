package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("회사명·학교 공개 (UserProfileEntity)")
class UserProfilePublicItemTest {

    private final UserProfileEntity profile = UserProfileEntity.create(
            new AccountInternalDto.ProfileSource(1L, "member", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district", null, null),
            MemberCommand.UserProfileCommand.basic("닉네임", GenderCode.MALE, LocalDate.of(2000, 1, 1)));

    @Test
    @DisplayName("기본은 비공개이고, 회사명 없이는 공개할 수 없다. 상세 직업은 그대로다")
    void company() {
        assertThat(profile.getCompanyPublic()).isEqualTo(YesNoCode.NO);
        assertThat(profile.getSchoolPublic()).isEqualTo(YesNoCode.NO);

        assertThatThrownBy(() -> profile.changeJob(new MemberProfileDto.JobGroup(null, "개발자", null, "  ", YesNoCode.YES)))
                .isInstanceOf(BadRequestException.class);

        profile.changeJob(new MemberProfileDto.JobGroup(null, "개발자", null, " 노바 ", YesNoCode.YES));
        assertThat(profile.getCompanyName()).isEqualTo("노바");
        assertThat(profile.getCompanyPublic()).isEqualTo(YesNoCode.YES);
        assertThat(profile.getJobDetail()).isEqualTo("개발자");

        profile.changeJob(new MemberProfileDto.JobGroup(null, "개발자", null, null, null));
        assertThat(profile.getCompanyName()).isNull();
        assertThat(profile.getCompanyPublic()).isEqualTo(YesNoCode.NO);
    }

    @Test
    @DisplayName("탈퇴 회원의 회사명·학교를 지운다")
    void purge() {
        profile.changeJob(new MemberProfileDto.JobGroup(null, null, null, "노바", YesNoCode.YES));
        profile.changeEducation(new MemberProfileDto.EducationGroup(null, null, null, null, null, null, "해님", "대학원", "전공", YesNoCode.YES));

        profile.purge();

        assertThat(profile.getCompanyName()).isNull();
        assertThat(profile.getKindergarten()).isNull();
        assertThat(profile.getGraduateSchool()).isNull();
        assertThat(profile.getSchoolPublic()).isEqualTo(YesNoCode.NO);
    }
}
