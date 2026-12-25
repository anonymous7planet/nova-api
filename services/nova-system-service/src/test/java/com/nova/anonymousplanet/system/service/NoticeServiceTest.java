package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
import com.nova.anonymousplanet.system.repository.NoticeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : NoticeServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class NoticeServiceTest {

    /** 서버 시계는 UTC 01:00, 한국은 10:00 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 10, 0);
    private static final UserInfo ADMIN = user(UserRoleCode.ADMIN);

    private final NoticeRepository notices = mock(NoticeRepository.class);
    private final NoticeService service = new NoticeService(notices, CLOCK);

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static NoticeDto.SaveRequest request(LocalDateTime publishAt, boolean pinned) {
        return new NoticeDto.SaveRequest(DisplaySiteCode.NOVA_APP, "제목", "Title", " ", null, "첫 줄\r\n둘째 줄", "Content", null, null, pinned, publishAt);
    }

    private NoticeEntity saved(LocalDateTime publishAt, boolean visible) {
        NoticeEntity notice = NoticeEntity.create(request(publishAt, false));
        notice.changeVisibility(visible);
        when(notices.findById(1L)).thenReturn(Optional.of(notice));
        return notice;
    }

    @Test
    @DisplayName("등록하면 숨긴 상태이고, 공개하면 게시 일시에 맞춰 상태가 바뀐다")
    void createHiddenThenShow() {
        when(notices.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create(ADMIN, request(NOW, false)).status()).isEqualTo(NoticeStatusCode.HIDDEN);

        saved(NOW, false);
        assertThat(service.changeVisibility(ADMIN, 1L, true).status()).isEqualTo(NoticeStatusCode.ACTIVE);
        assertThat(service.changeVisibility(ADMIN, 1L, false).status()).isEqualTo(NoticeStatusCode.HIDDEN);
        saved(NOW.plusSeconds(1), false);
        assertThat(service.changeVisibility(ADMIN, 1L, true).status()).isEqualTo(NoticeStatusCode.SCHEDULED);
    }

    @Test
    @DisplayName("화면용 상세: 게시 중이면 보이고, 없는 언어는 한국어, 줄바꿈은 하나로 맞춘다")
    void detail() {
        saved(NOW, true);
        assertThat(service.getNotice(1L, "ja")).satisfies(notice -> {
            assertThat(notice.title()).isEqualTo("제목");
            assertThat(notice.content()).isEqualTo("첫 줄\n둘째 줄");
        });
        assertThat(service.getNotice(1L, "en").title()).isEqualTo("Title");
    }

    @Test
    @DisplayName("화면용 상세: 숨겼거나 게시 전이거나 없으면 똑같이 404, 관리자는 볼 수 있다")
    void hiddenDetail() {
        saved(NOW, false);
        assertThatThrownBy(() -> service.getNotice(1L, "ko")).isInstanceOf(NotFoundException.class);
        saved(NOW.plusSeconds(1), true);
        assertThatThrownBy(() -> service.getNotice(1L, "ko")).isInstanceOf(NotFoundException.class);
        assertThat(service.getForAdmin(1L).status()).isEqualTo(NoticeStatusCode.SCHEDULED);
        assertThatThrownBy(() -> service.getNotice(9L, "ko")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getForAdmin(9L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("수정은 통째로 바꾸고 공개 여부는 그대로 둔다")
    void update() {
        saved(NOW, true);
        NoticeDto.AdminNoticeResponse response = service.update(ADMIN, 1L, request(NOW.minusDays(1), true));
        assertThat(response.pinned()).isTrue();
        assertThat(response.publishAt()).isEqualTo(NOW.minusDays(1));
        assertThat(response.visible()).isTrue();
    }

    @Test
    @DisplayName("삭제: 공개 중이어도 지우고, 없는 번호면 404")
    void delete() {
        NoticeEntity notice = saved(NOW, true);
        service.delete(ADMIN, 1L);
        verify(notices).delete(notice);
        assertThatThrownBy(() -> service.delete(ADMIN, 9L)).isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = {"MANAGER", "ANALYST", "USER"})
    @DisplayName("관리자보다 낮은 권한은 바꿀 수 없다")
    void forbidden(UserRoleCode role) {
        assertThatThrownBy(() -> service.create(user(role), request(NOW, false))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(user(role), 1L, request(NOW, false))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeVisibility(user(role), 1L, true)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(user(role), 1L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(notices);
    }
}
