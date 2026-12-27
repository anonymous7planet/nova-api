package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.DatingItemCode;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIdealRepository;
import com.nova.anonymousplanet.auth.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;

import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.DATE;
import static com.nova.anonymousplanet.sample.constant.ServiceModeCode.MATCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : DatingItemServiceTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개팅/맞선 필수 항목: 서비스마다 다른 항목, 사진 장수 경계
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class DatingItemServiceTest {

    private final UserProfileImageRepository images = mock(UserProfileImageRepository.class);
    private final UserHobbyRepository hobbies = mock(UserHobbyRepository.class);
    private final UserIntroductionRepository introductions = mock(UserIntroductionRepository.class);
    private final UserIdealRepository ideals = mock(UserIdealRepository.class);
    private final DatingItemService service = new DatingItemService(images, hobbies, introductions, ideals);
    private final UserProfileEntity profile = mock(UserProfileEntity.class);

    @Test
    @DisplayName("아무것도 없으면 맞선은 모든 항목, 소개팅은 맞선 전용 항목을 뺀 11개가 모자란다")
    void everythingMissing() {
        assertThat(service.findMissing(profile, MATCH)).containsExactly(DatingItemCode.values());
        assertThat(service.findMissing(profile, DATE)).hasSize(11)
                .containsExactlyElementsOf(Arrays.stream(DatingItemCode.values()).filter(item -> !item.isMatchOnly()).toList());
    }

    @Test
    @DisplayName("소개팅 항목만 채우면 소개팅은 켤 수 있고 맞선은 400이다. 사진은 3장부터")
    void dateItems() {
        when(profile.getId()).thenReturn(1L);
        when(images.countByUserId(1L)).thenReturn(2L);
        when(hobbies.existsByUserId(1L)).thenReturn(true);
        when(introductions.existsByUserId(1L)).thenReturn(true);
        when(ideals.existsById(1L)).thenReturn(true);
        when(profile.getHeight()).thenReturn(BigDecimal.TEN);
        when(profile.getJobCategory()).thenReturn(JobCategoryCode.values()[0]);
        when(profile.getEducationLevel()).thenReturn(EducationLevelCode.values()[0]);
        when(profile.getIsSmoker()).thenReturn(YesNoCode.NO);
        when(profile.getIsDrinker()).thenReturn(YesNoCode.NO);
        assertThat(service.findMissing(profile, DATE)).containsExactly(DatingItemCode.PHOTO, DatingItemCode.ID_PHOTO, DatingItemCode.RELIGION);
        when(profile.getReligion()).thenReturn(ReligionCode.NONE);
        assertThat(service.findMissing(profile, DATE)).containsExactly(DatingItemCode.PHOTO, DatingItemCode.ID_PHOTO);
        when(images.existsByUserIdAndIdPhoto(1L, YesNoCode.YES)).thenReturn(true);
        assertThat(service.findMissing(profile, DATE)).containsExactly(DatingItemCode.PHOTO);

        when(images.countByUserId(1L)).thenReturn(3L);
        assertThatCode(() -> service.requireComplete(profile, DATE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.requireComplete(profile, MATCH))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.DATING_ITEM_REQUIRED));
    }
}
