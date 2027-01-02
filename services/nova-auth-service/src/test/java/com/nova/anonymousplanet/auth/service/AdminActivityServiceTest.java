package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.AdminActivityProperties;
import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.entity.AdminActivityLogEntity;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.ActivityExportTooLargeException;
import com.nova.anonymousplanet.auth.repository.AdminActivityLogRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent;
import com.nova.anonymousplanet.security.activity.AdminActivityRecord;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminActivityServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 저장·조회·다운로드·자동 삭제 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminActivityServiceTest {

    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-24T05:03:00Z"), ZoneId.of("Asia/Seoul"));
    private static final AdminActivityDto.SearchQuery ALL = new AdminActivityDto.SearchQuery(null, null, null, null, null);

    private final AdminActivityLogRepository logs = mock(AdminActivityLogRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AdminActivityService service = new AdminActivityService(logs, users, NOW, mock(ActivityMemberSearch.class));

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static AdminActivityRecord activity(UserInfo user, String loginId, String owner, String reason, int status) {
        return new AdminActivityRecord(user, loginId, owner, "MEMBER_SUSPEND", "회원 정지", "member", reason,
                List.of(new ActivityChange("상태", "정상", "정지")), "POST", "/v1/admin/members/member/suspend", status, null, "203.0.113.10");
    }

    private AdminActivityLogEntity saved() {
        ArgumentCaptor<AdminActivityLogEntity> log = ArgumentCaptor.forClass(AdminActivityLogEntity.class);
        verify(logs).save(log.capture());
        return log.getValue();
    }

    private static UserEntity account(UserRoleCode role) {
        UserEntity account = mock(UserEntity.class);
        when(account.getUuid()).thenReturn("uuid");
        when(account.getLoginId()).thenReturn("planet01");
        when(account.getRole()).thenReturn(role);
        return account;
    }

    @Test
    @DisplayName("관리자의 요청은 아이디·권한·일시와 함께 저장한다")
    void savesAdmin() {
        UserEntity admin = account(UserRoleCode.MANAGER);
        when(users.findByUuid("uuid")).thenReturn(Optional.of(admin));
        service.record(activity(user(UserRoleCode.MANAGER), null, null, "욕설", 200));
        AdminActivityLogEntity log = saved();
        assertThat(log.getAdminLoginId()).isEqualTo("planet01");
        assertThat(log.getAdminRole()).isEqualTo(UserRoleCode.MANAGER);
        assertThat(log.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 12, 24, 14, 3));
        assertThat(log.getChanges()).hasSize(1);
    }

    @Test
    @DisplayName("다른 서비스가 보낸 활동은 도착한 때가 아니라 일어난 때로 저장하고, 아이디는 uuid 로 찾는다")
    void savesEvent() {
        UserEntity admin = account(UserRoleCode.ADMIN);
        when(users.findByUuid("uuid")).thenReturn(Optional.of(admin));
        service.record(new AdminActivityEvent(Instant.parse("2026-12-24T01:00:00Z"), "uuid", UserRoleCode.ADMIN, "CODE_UPDATE", "공통 코드 수정", "REGION_SEOUL", null,
                List.of(new ActivityChange("순서", "1", "2")), "PUT", "/v1/admin/codes/REGION_SEOUL", 200, null, "203.0.113.10"));
        AdminActivityLogEntity log = saved();
        assertThat(log.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 12, 24, 10, 0));
        assertThat(log.getAdminLoginId()).isEqualTo("planet01");
        assertThat(log.getAdminRole()).isEqualTo(UserRoleCode.ADMIN);
        assertThat(log.getTarget()).isEqualTo("REGION_SEOUL");
        assertThat(log.getChanges()).containsExactly(new ActivityChange("순서", "1", "2"));
        assertThat(log.getIpAddress()).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("실패한 요청은 전/후 값을 버리고, 긴 사유는 200자로 자른다")
    void failedAndLongReason() {
        service.record(activity(user(UserRoleCode.ADMIN), null, null, "가".repeat(199) + "😀", 400));
        assertThat(saved().getChanges()).isEmpty();
        assertThat(saved().getReason()).as("이모지를 반으로 자르지 않음").isEqualTo("가".repeat(199));
    }

    @Test
    @DisplayName("일반 회원과 누구인지 모르는 요청은 저장하지 않는다")
    void ignoresMembers() {
        UserEntity member = account(UserRoleCode.USER);
        when(users.findByUuid("member-uuid")).thenReturn(Optional.of(member));
        service.record(activity(user(UserRoleCode.USER), null, null, null, 403));
        service.record(activity(null, null, "member-uuid", null, 200));
        service.record(activity(null, null, null, null, 400));
        verifyNoInteractions(logs);
    }

    @Test
    @DisplayName("관리자의 로그아웃과 없는 아이디의 로그인 시도는 저장한다")
    void logoutAndUnknownLogin() {
        UserEntity admin = account(UserRoleCode.ADMIN);
        when(users.findByUuid("uuid")).thenReturn(Optional.of(admin));
        service.record(activity(null, null, "uuid", null, 200));
        service.record(activity(null, "nobody", null, null, 400));
        ArgumentCaptor<AdminActivityLogEntity> log = ArgumentCaptor.forClass(AdminActivityLogEntity.class);
        verify(logs, times(2)).save(log.capture());
        assertThat(log.getAllValues().get(0).getAdminLoginId()).isEqualTo("planet01");
        assertThat(log.getAllValues().get(1).getAdminLoginId()).isEqualTo("nobody");
        assertThat(log.getAllValues().get(1).getAdminUuid()).isNull();
    }

    @Test
    @DisplayName("조회와 다운로드는 ADMIN 만 할 수 있다")
    void onlySuperAdmin() {
        for (UserRoleCode role : new UserRoleCode[]{UserRoleCode.ADMIN, UserRoleCode.MANAGER, UserRoleCode.ANALYST, UserRoleCode.USER}) {
            assertThatThrownBy(() -> service.getActivities(user(role), ALL, 0, 20)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.exportCsv(user(role), ALL)).isInstanceOf(ForbiddenException.class);
        }
        verifyNoInteractions(logs);
    }

    @Test
    @DisplayName("CSV: 한글 BOM, 전/후 값, 따옴표 처리를 하고 수식으로 실행될 사유를 막는다. 10,000건을 넘으면 400")
    void exportCsv() {
        AdminActivityLogEntity log = AdminActivityLogEntity.builder().occurredAt(LocalDateTime.of(2026, 12, 24, 14, 3)).action("MEMBER_SUSPEND")
                .actionName("회원 정지").reason("=HYPERLINK(\"x\")").changes(List.of(new ActivityChange("상태", null, "정지"))).httpMethod("POST").path("/p").httpStatus(200).build();
        when(logs.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(log), PageRequest.of(0, 10_000), 1));
        assertThat(new String(service.exportCsv(user(UserRoleCode.SYSTEM), ALL), StandardCharsets.UTF_8))
                .startsWith("\uFEFF\"번호\",").contains("\"2026-12-24 14:03:00\"", "\"'=HYPERLINK(\"\"x\"\")\"", "\"상태: 없음 → 정지\"", "\"성공\"");

        when(logs.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(java.util.Collections.nCopies(10_000, log), PageRequest.of(0, 10_000), 10_001));
        assertThatThrownBy(() -> service.exportCsv(user(UserRoleCode.SYSTEM), ALL)).isInstanceOf(ActivityExportTooLargeException.class);
    }

    @Test
    @DisplayName("자동 삭제: 보관 기간이 지난 것만 나눠서 끝까지 지우고, 30일보다 짧은 설정은 거부한다")
    void deleteExpired() {
        when(logs.deleteOlderThan(any(), anyInt())).thenReturn(AdminActivityCleaner.BATCH, 3);
        new AdminActivityCleaner(logs, new AdminActivityProperties(Duration.ofDays(365)), NOW).deleteExpired();
        verify(logs, times(2)).deleteOlderThan(LocalDateTime.of(2025, 12, 24, 14, 3), AdminActivityCleaner.BATCH);
        assertThatThrownBy(() -> new AdminActivityProperties(Duration.ofDays(29))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("조회 조건: 빈 값은 조건 없음, 관리자 아이디는 소문자")
    void searchQuery() {
        assertThat(new AdminActivityDto.SearchQuery(" Planet01 ", " ", "", null, null)).isEqualTo(new AdminActivityDto.SearchQuery("planet01", null, null, null, null));
    }
}
