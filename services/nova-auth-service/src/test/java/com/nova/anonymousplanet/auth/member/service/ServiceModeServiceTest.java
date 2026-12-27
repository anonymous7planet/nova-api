package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.auth.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.auth.member.dto.v1.ServiceModeDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.NONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ServiceModeServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 나이별 서비스 구분 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class ServiceModeServiceTest {

    /** 한국 시간으로는 12월 25일 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T15:30:00Z"), ZoneOffset.UTC);

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final DatingItemService items = mock(DatingItemService.class);
    private final ServiceModeService service = new ServiceModeService(new ServiceModeProperties(24, 31), profiles, items, CLOCK);

    private UserProfileEntity member(LocalDate birthDate) {
        MemberCommand.UserProfileCommand command = mock(MemberCommand.UserProfileCommand.class);
        when(command.birthDate()).thenReturn(birthDate);
        UserProfileEntity profile = UserProfileEntity.create(new MemberAccountDto.Created(1L, "member", UserStatusCode.NORMAL, null, null, "enc-city", "hash", "enc-district", null, null), command);
        when(profiles.findById(1L)).thenReturn(Optional.of(profile));
        when(profiles.findForUpdate(1L)).thenReturn(Optional.of(profile));
        return profile;
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            "2002-12-26, -, DATE, false", "2002-12-26, MATCH, DATE, false",
            "2002-12-25, -, DATE, true", "2002-12-25, MATCH, MATCH, true", "1995-12-26, DATE, DATE, true", "1995-12-26, MATCH, MATCH, true",
            "1995-12-25, -, MATCH, false", "1995-12-25, DATE, MATCH, false", "-, MATCH, DATE, false"})
    @DisplayName("23세까지 소개팅, 24~30세는 고른 것(없으면 소개팅), 31세부터 맞선")
    void byAge(LocalDate birthDate, ServiceModeCode selected, ServiceModeCode expected, boolean both) {
        assertThat(service.resolve(birthDate, selected)).isEqualTo(expected);
        assertThat(service.selectable(birthDate)).hasSize(both ? 2 : 1).contains(expected);
    }

    @Test
    @DisplayName("둘 다 쓸 수 있는 나이는 바꿀 수 있고, 아니거나 없는 서비스면 400 이며 그대로다")
    void change() {
        UserProfileEntity profile = member(LocalDate.of(2000, 1, 1));
        assertThat(service.change(1L, MATCH)).isEqualTo(new ServiceModeDto.ServiceModeResponse(MATCH, List.of(DATE, MATCH)));
        assertThat(profile.getServiceMode()).isEqualTo(MATCH);
        assertThatThrownBy(() -> service.change(1L, NONE)).isInstanceOf(BadRequestException.class);
        assertThat(profile.getServiceMode()).isEqualTo(MATCH);

        UserProfileEntity young = member(LocalDate.of(2005, 1, 1));
        assertThatThrownBy(() -> service.change(1L, MATCH)).isInstanceOf(BadRequestException.class);
        assertThat(young.getSelectedMode()).isNull();
    }

    @Test
    @DisplayName("승인 대기 중에 고르면 승인 전 상태를 지키고, 고른 값만 적어 둔다")
    void changeWhileWaiting() {
        UserProfileEntity profile = member(LocalDate.of(2000, 1, 1));
        profile.waitForApproval();
        assertThat(service.change(1L, MATCH).serviceMode()).isEqualTo(MATCH);
        assertThat(profile.getServiceMode()).isEqualTo(NONE);
        assertThat(profile.getSelectedMode()).isEqualTo(MATCH);
    }

    @Test
    @DisplayName("한국 날짜로 31세가 된 회원은 맞선으로, 24세가 안 된 회원은 소개팅으로 옮긴다")
    void moveByAge() {
        service.moveByAge();
        verify(profiles).moveToMatch(LocalDate.of(1995, 12, 25));
        verify(profiles).moveToDate(LocalDate.of(2002, 12, 25));
    }

    @ParameterizedTest
    @CsvSource({"18, 31", "25, 24"})
    @DisplayName("성인보다 낮거나 순서가 거꾸로인 설정이면 서버가 시작되지 않는다")
    void invalidSetting(int matchFrom, int matchOnlyFrom) {
        assertThatThrownBy(() -> new ServiceModeProperties(matchFrom, matchOnlyFrom)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("소개팅/맞선을 켠 회원이 다른 서비스로 바꿀 때만 필수 항목을 검사하고, 모자라면 바뀌지 않는다")
    void changeRequiresItems() {
        UserProfileEntity profile = member(LocalDate.of(2000, 1, 1));
        org.mockito.Mockito.doThrow(new BadRequestException(com.nova.anonymousplanet.auth.exception.AuthErrorCode.DATING_ITEM_REQUIRED))
                .when(items).requireComplete(profile, MATCH);
        profile.changeMode(com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING, true);
        assertThatThrownBy(() -> service.change(1L, MATCH)).isInstanceOf(BadRequestException.class);
        assertThat(profile.getServiceMode()).isEqualTo(DATE);
        assertThat(service.change(1L, DATE).serviceMode()).as("쓰던 서비스를 다시 고르는 것은 된다").isEqualTo(DATE);

        profile.changeMode(com.nova.anonymousplanet.auth.member.constant.MemberModeCode.DATING, false);
        assertThat(service.change(1L, MATCH).serviceMode()).as("꺼져 있으면 켤 때 검사한다").isEqualTo(MATCH);
    }
}
