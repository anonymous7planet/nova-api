package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.dto.v1.DisplayDto;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.DisplayRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Limit;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : AdminDisplayServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너 관리와 노출 조회 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminDisplayServiceTest {

    /** 서버 시계는 UTC 01:00, 한국은 10:00 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 10, 0);
    private static final UserInfo ADMIN = user(UserRoleCode.ADMIN);

    private final DisplayRepository displays = mock(DisplayRepository.class);
    private final com.nova.anonymousplanet.system.storage.DisplayImageStorage images = mock(com.nova.anonymousplanet.system.storage.DisplayImageStorage.class);
    private final AdminDisplayService service = new AdminDisplayService(displays, CLOCK, images);

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static AdminDisplayDto.SaveRequest request(DisplayShapeCode shape, String content, String contentEn, String button, String buttonEn,
                                                       String link, LocalDateTime start, LocalDateTime end) {
        return new AdminDisplayDto.SaveRequest(DisplaySiteCode.NOVA_APP, shape, DisplayAudienceCode.ALL, "제목", "Title", " ", null,
                content, contentEn, null, null, button, buttonEn, null, null, link, start, end, 1, null);
    }

    private static AdminDisplayDto.SaveRequest popup(LocalDateTime start, LocalDateTime end) {
        return request(DisplayShapeCode.CENTER_POPUP, "본문", "Content", null, null, null, start, end);
    }

    private void assertError(AdminDisplayDto.SaveRequest request, SystemErrorCode expected) {
        assertThatThrownBy(() -> service.create(ADMIN, request))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
        verifyNoInteractions(displays);
    }

    @Test
    @DisplayName("등록하면 꺼진 상태이고, 켜면 한국 시간 기준으로 노출 중이 된다")
    void createHiddenThenShow() {
        when(displays.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create(ADMIN, popup(NOW, NOW.plusDays(1))).status()).isEqualTo(DisplayStatusCode.HIDDEN);

        DisplayEntity saved = DisplayEntity.create(popup(NOW, NOW.plusDays(1)));
        when(displays.findById(1L)).thenReturn(Optional.of(saved));
        assertThat(service.changeVisibility(ADMIN, 1L, true)).satisfies(response -> {
            assertThat(response.visible()).isTrue();
            assertThat(response.status()).isEqualTo(DisplayStatusCode.ACTIVE);
        });
        assertThat(service.changeVisibility(ADMIN, 1L, false).status()).isEqualTo(DisplayStatusCode.HIDDEN);
    }

    private static AdminDisplayDto.SaveRequest imageRequest() {
        return new AdminDisplayDto.SaveRequest(DisplaySiteCode.NOVA_APP, DisplayShapeCode.CENTER_POPUP, DisplayAudienceCode.ALL, "제목", "Title", null, null,
                "본문", null, null, null, "보기", null, null, null, "/notices", NOW, NOW.plusDays(1), 1,
                com.nova.anonymousplanet.system.constant.DisplayContentTypeCode.IMAGE);
    }

    @Test
    @DisplayName("이미지 종류는 본문·버튼을 버리고 링크만 두며, 한국어 이미지가 있어야 켠다")
    void imageType() {
        DisplayEntity display = DisplayEntity.create(imageRequest());
        assertThat(display.getContent()).isNull();
        assertThat(display.getButtonText()).isNull();
        assertThat(display.getLinkUrl()).isEqualTo("/notices");
        when(displays.findById(1L)).thenReturn(Optional.of(display));
        assertThatThrownBy(() -> service.changeVisibility(ADMIN, 1L, true)).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(SystemErrorCode.DISPLAY_IMAGE_REQUIRED));

        when(images.save(any(), org.mockito.ArgumentMatchers.eq("png"))).thenReturn("new.png");
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
        var response = service.uploadImage(ADMIN, 1L, "ko", new org.springframework.mock.web.MockMultipartFile("file", "a.jpg", "image/jpeg", png));

        assertThat(response.imageUrl()).isEqualTo("/api/system/v1/displays/images/new.png");
        assertThat(service.changeVisibility(ADMIN, 1L, true).visible()).isTrue();
        assertThat(display.imageIn("ja")).as("없는 언어는 한국어 이미지").isEqualTo("new.png");
    }

    @Test
    @DisplayName("JPG·PNG 가 아니거나 2MB 를 넘으면 저장하지 않는다")
    void invalidImage() {
        when(displays.findById(1L)).thenReturn(Optional.of(DisplayEntity.create(imageRequest())));
        byte[] big = new byte[2 * 1024 * 1024 + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;
        for (byte[] content : new byte[][]{"GIF89a".getBytes(), big, new byte[0]}) {
            assertThatThrownBy(() -> service.uploadImage(ADMIN, 1L, "ko", new org.springframework.mock.web.MockMultipartFile("file", content)))
                    .isInstanceOfSatisfying(NovaApplicationException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(SystemErrorCode.DISPLAY_IMAGE_INVALID));
        }
        verifyNoInteractions(images);
    }

    @Test
    @DisplayName("종류는 바꿀 수 없고, 글 종류에는 이미지를 올릴 수 없다")
    void typeIsFixed() {
        when(displays.findById(1L)).thenReturn(Optional.of(DisplayEntity.create(popup(NOW, NOW.plusDays(1)))));
        assertThatThrownBy(() -> service.update(ADMIN, 1L, imageRequest())).isInstanceOfSatisfying(NovaApplicationException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(SystemErrorCode.DISPLAY_TYPE_FIXED));
        assertThatThrownBy(() -> service.uploadImage(ADMIN, 1L, "ko", new org.springframework.mock.web.MockMultipartFile("file", new byte[]{1})))
                .isInstanceOfSatisfying(NovaApplicationException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(SystemErrorCode.DISPLAY_NOT_IMAGE_TYPE));
    }

    @ParameterizedTest
    @CsvSource({"2026-12-24T10:00:01, 2026-12-25T00:00, SCHEDULED", "2026-12-24T10:00, 2026-12-25T00:00, ACTIVE",
            "2026-12-24T09:00, 2026-12-24T10:00:01, ACTIVE", "2026-12-24T09:00, 2026-12-24T10:00, ENDED"})
    @DisplayName("켜진 것의 상태: 시작 시각은 포함하고 종료 시각은 포함하지 않는다")
    void status(LocalDateTime start, LocalDateTime end, DisplayStatusCode expected) {
        DisplayEntity display = DisplayEntity.create(popup(start, end));
        display.changeVisibility(true);
        assertThat(display.statusAt(NOW)).isEqualTo(expected);
    }

    @Test
    @DisplayName("수정은 통째로 바꾸고 켜짐 여부는 그대로 둔다")
    void update() {
        DisplayEntity display = DisplayEntity.create(request(DisplayShapeCode.CENTER_POPUP, "본문", "Content", "보기", "See", "/a", NOW, NOW.plusDays(1)));
        display.changeVisibility(true);
        when(displays.findById(1L)).thenReturn(Optional.of(display));
        AdminDisplayDto.DisplayResponse response = service.update(ADMIN, 1L,
                request(DisplayShapeCode.TOP_BANNER, null, null, null, null, null, NOW, NOW.plusDays(2)));
        assertThat(response.shape()).isEqualTo(DisplayShapeCode.TOP_BANNER);
        assertThat(response.linkUrl()).isNull();
        assertThat(response.content()).isNull();
        assertThat(response.visible()).isTrue();
    }

    @Test
    @DisplayName("종료가 시작과 같거나 빠르면 400")
    void period() {
        assertError(popup(NOW, NOW), SystemErrorCode.INVALID_DISPLAY_PERIOD);
        assertError(popup(NOW, NOW.minusSeconds(1)), SystemErrorCode.INVALID_DISPLAY_PERIOD);
    }

    @Test
    @DisplayName("팝업은 한국어·영어 본문이 필요하고, 띠 배너는 없어도 된다")
    void content() {
        assertError(request(DisplayShapeCode.BOTTOM_POPUP, "본문", " ", null, null, null, NOW, NOW.plusDays(1)), SystemErrorCode.DISPLAY_CONTENT_REQUIRED);
        assertError(request(DisplayShapeCode.CENTER_POPUP, null, "Content", null, null, null, NOW, NOW.plusDays(1)), SystemErrorCode.DISPLAY_CONTENT_REQUIRED);
        when(displays.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create(ADMIN, request(DisplayShapeCode.TOP_BANNER, null, null, null, null, null, NOW, NOW.plusDays(1))).content()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"보기, See,", "보기,, /a", ", See, /a", ",, /a"})
    @DisplayName("버튼 글자(한국어·영어)와 링크 중 일부만 있으면 400")
    void button(String button, String buttonEn, String link) {
        assertError(request(DisplayShapeCode.CENTER_POPUP, "본문", "Content", button, buttonEn, link, NOW, NOW.plusDays(1)), SystemErrorCode.DISPLAY_BUTTON_INCOMPLETE);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = {"MANAGER", "ANALYST", "USER"})
    @DisplayName("관리자보다 낮은 권한은 바꿀 수 없다")
    void forbidden(UserRoleCode role) {
        AdminDisplayDto.SaveRequest request = popup(NOW, NOW.plusDays(1));
        assertThatThrownBy(() -> service.create(user(role), request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(user(role), 1L, request)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeVisibility(user(role), 1L, true)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(displays);
    }

    @Test
    @DisplayName("없는 번호면 404")
    void notFound() {
        when(displays.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getDisplay(9L))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(SystemErrorCode.DISPLAY_NOT_FOUND));
    }

    @Test
    @DisplayName("화면용 조회: 팝업 3개·배너 2개까지, 로그인 여부에 맞는 대상만 찾고, 없는 언어는 한국어로 준다")
    void active() {
        DisplayEntity popup = DisplayEntity.create(popup(NOW, NOW.plusDays(1)));
        when(displays.findActive(DisplaySiteCode.NOVA_APP, YesNoCode.YES, NOW, List.of(DisplayAudienceCode.ALL, DisplayAudienceCode.MEMBER),
                List.of(DisplayShapeCode.CENTER_POPUP, DisplayShapeCode.BOTTOM_POPUP), Limit.of(3))).thenReturn(List.of(popup));
        when(displays.findActive(DisplaySiteCode.NOVA_APP, YesNoCode.YES, NOW, List.of(DisplayAudienceCode.ALL, DisplayAudienceCode.GUEST),
                List.of(DisplayShapeCode.TOP_BANNER), Limit.of(2))).thenReturn(List.of(popup));
        DisplayService displayService = new DisplayService(displays, CLOCK);

        DisplayDto.DisplaysResponse member = displayService.getActive(DisplaySiteCode.NOVA_APP, true, "ja");
        assertThat(member.popups()).singleElement().satisfies(item -> assertThat(item.title()).isEqualTo("제목"));
        assertThat(member.banners()).isEmpty();
        DisplayDto.DisplaysResponse guest = displayService.getActive(DisplaySiteCode.NOVA_APP, false, "en");
        assertThat(guest.popups()).isEmpty();
        assertThat(guest.banners()).singleElement().satisfies(item -> assertThat(item.title()).isEqualTo("Title"));
    }
}
