package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.constant.DatingItemCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.dto.v1.MemberModeDto;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.nova.anonymousplanet.member.constant.MemberModeCode.DATING;
import static com.nova.anonymousplanet.member.constant.MemberModeCode.FRIEND;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.NONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : MemberModeServiceTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 모드 켜기·끄기: 처음 상태, 서로 영향 없음, 성별과 나이 제한
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class MemberModeServiceTest {

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final DatingItemService items = mock(DatingItemService.class);
    private final MemberModeService service = new MemberModeService(profiles, new ServiceModeService(new ServiceModeProperties(24, 31), profiles, items,
            Clock.fixed(Instant.parse("2026-12-26T00:00:00Z"), ZoneOffset.UTC)), items,
            mock(com.nova.anonymousplanet.member.repository.MemberApplicationRepository.class),
            Clock.fixed(Instant.parse("2026-12-26T00:00:00Z"), ZoneOffset.UTC));
    private static final List<MemberModeDto.RequirementResponse> NOTHING_MISSING = List.of(
            new MemberModeDto.RequirementResponse(DATE, List.of()), new MemberModeDto.RequirementResponse(MATCH, List.of()));

    private UserProfileEntity member(int birthYear, GenderCode gender) {
        MemberCommand.UserProfileCommand command = mock(MemberCommand.UserProfileCommand.class);
        when(command.birthDate()).thenReturn(LocalDate.of(birthYear, 1, 1));
        when(command.gender()).thenReturn(gender);
        UserProfileEntity profile = UserProfileEntity.create(new com.nova.anonymousplanet.client.account.AccountInternalDto.ProfileSource(1L, "member", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district", null, null), command);
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(profile));
        // 소개팅 승인을 받고 꺼 둔 회원
        profile.approveDating(java.time.LocalDateTime.of(2026, 12, 1, 0, 0));
        profile.changeMode(MemberModeCode.DATING, false);
        return profile;
    }

    private MemberModeDto.ModesResponse turn(MemberModeCode mode, boolean enabled) {
        return service.change(1L, mode, new MemberModeDto.ChangeRequest(enabled, null));
    }

    @Test
    @DisplayName("소개팅 나이는 승인받지 않았거나 끈 지 6개월이 지나면 신청해야 켤 수 있다")
    void datingNeedsApproval() {
        UserProfileEntity profile = member(2000, GenderCode.MALE);
        profile.endDating(java.time.LocalDateTime.of(2026, 6, 25, 0, 0));

        assertRejected(new MemberModeDto.ChangeRequest(true, null), MemberErrorCode.DATING_APPLICATION_REQUIRED);

        profile.endDating(java.time.LocalDateTime.of(2026, 6, 27, 0, 0));
        turn(MemberModeCode.DATING, true);
        assertThat(profile.isDatingEnabled()).isTrue();
    }

    private void assertRejected(MemberModeDto.ChangeRequest request, MemberErrorCode code) {
        assertThatThrownBy(() -> service.change(1L, DATING, request))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("새 회원은 친구찾기만 켜져 있고, 두 모드는 서로 영향 없이 켜고 끈다")
    void turnOnAndOff() {
        UserProfileEntity profile = member(2000, GenderCode.FEMALE);
        assertThat(service.get(1L)).isEqualTo(new MemberModeDto.ModesResponse(true, false, true, DATE, List.of(DATE, MATCH), NOTHING_MISSING));

        assertThat(turn(DATING, true)).isEqualTo(new MemberModeDto.ModesResponse(true, true, true, DATE, List.of(DATE, MATCH), NOTHING_MISSING));
        assertThat(turn(FRIEND, false).datingEnabled()).isTrue();
        assertRejected(new MemberModeDto.ChangeRequest(false, null), MemberErrorCode.MEMBER_MODE_REQUIRED);
        assertThat(profile.isDatingEnabled()).as("마지막 모드는 꺼지지 않는다").isTrue();
        assertThat(turn(FRIEND, true).friendEnabled()).isTrue();
        assertThat(turn(DATING, false).datingEnabled()).isFalse();
        assertThat(profile.getServiceMode()).as("꺼도 고른 서비스는 남는다").isEqualTo(DATE);
    }

    @Test
    @DisplayName("켜면서 서비스를 고를 수 있고, 나이에 맞지 않으면 켜지지 않는다")
    void chooseService() {
        UserProfileEntity approved = member(2000, GenderCode.MALE);
        assertRejected(new MemberModeDto.ChangeRequest(true, MATCH), MemberErrorCode.MATCH_APPLICATION_REQUIRED);
        approved.markMatchApproved(java.time.LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(service.change(1L, DATING, new MemberModeDto.ChangeRequest(true, MATCH)).serviceMode()).isEqualTo(MATCH);

        UserProfileEntity young = member(2005, GenderCode.MALE);
        assertRejected(new MemberModeDto.ChangeRequest(true, MATCH), MemberErrorCode.SERVICE_MODE_NOT_SELECTABLE);
        assertThat(young.isDatingEnabled()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = GenderCode.class, names = "OTHER")
    @DisplayName("성별이 기타이거나 없으면 소개팅/맞선을 켤 수 없고, 하나뿐인 친구찾기는 끌 수 없다")
    void genderRequired(GenderCode gender) {
        UserProfileEntity profile = member(2000, gender);
        assertThat(service.get(1L).datingAvailable()).isFalse();
        assertRejected(new MemberModeDto.ChangeRequest(true, null), MemberErrorCode.DATING_GENDER_REQUIRED);
        assertThat(profile.isDatingEnabled()).isFalse();
        assertThat(turn(DATING, false).datingEnabled()).isFalse();
        assertThatThrownBy(() -> turn(FRIEND, false)).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_MODE_REQUIRED));
        assertThat(profile.isFriendEnabled()).isTrue();
    }

    @Test
    @DisplayName("관리자에게는 소개팅/맞선을 켠 회원의 서비스만 보인다. 승인 전 회원은 NONE 이다")
    void usedServiceMode() {
        UserProfileEntity profile = member(2000, GenderCode.MALE);
        assertThat(profile.getUsedServiceMode()).isNull();
        turn(DATING, true);
        assertThat(profile.getUsedServiceMode()).isEqualTo(DATE);
        turn(DATING, false);
        profile.waitForApproval();
        assertThat(profile.getUsedServiceMode()).isEqualTo(NONE);
    }

    @Test
    @DisplayName("필수 항목이 모자라면 켜지지 않고, 무엇이 모자란지 서비스마다 알려 준다. 이미 켠 회원은 그대로 켜져 있다")
    void itemsRequired() {
        UserProfileEntity profile = member(2000, GenderCode.MALE);
        when(items.findMissing(profile, MATCH)).thenReturn(List.of(DatingItemCode.INCOME));
        doThrow(new BadRequestException(MemberErrorCode.DATING_ITEM_REQUIRED)).when(items).requireComplete(profile, MATCH);

        assertRejected(new MemberModeDto.ChangeRequest(true, MATCH), MemberErrorCode.DATING_ITEM_REQUIRED);
        assertThat(profile.isDatingEnabled()).isFalse();
        assertThat(service.get(1L).requirements()).containsExactly(
                new MemberModeDto.RequirementResponse(DATE, List.of()), new MemberModeDto.RequirementResponse(MATCH, List.of(DatingItemCode.INCOME)));

        profile.changeMode(DATING, true); // 이 검사가 생기기 전에 켠 맞선 회원
        assertThat(turn(DATING, true).datingEnabled()).isTrue();
    }
}
