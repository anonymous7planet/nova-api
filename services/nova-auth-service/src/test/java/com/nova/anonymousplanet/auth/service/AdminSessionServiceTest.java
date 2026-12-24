package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminSessionDto;
import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.jwt.JwtRefreshTokenStore;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 관리자 세션 관리: 로그인 기기 조회, 강제 로그아웃
 */
@ExtendWith(MockitoExtension.class)
class AdminSessionServiceTest {

    private static final String TARGET_UUID = "target-uuid";
    private static final UserInfo MANAGER = operator(UserRoleCode.MANAGER);

    @Mock
    private JwtRefreshTokenStore tokenStore;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdminSessionService adminSessionService;

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("대상이 관리자 계정이면 최고관리자만 조회·로그아웃할 수 있다 (매니저·관리자는 403)")
    void adminTargetNeedsSuperAdmin() {
        when(userRepository.findByUuid(TARGET_UUID)).thenReturn(Optional.of(
                UserEntity.createAdminUser(TARGET_UUID, "planet02", "encoded", UserRoleCode.ANALYST)));
        for (UserRoleCode role : new UserRoleCode[]{UserRoleCode.MANAGER, UserRoleCode.ADMIN}) {
            assertThrows(ForbiddenException.class, () -> adminSessionService.getSessions(operator(role), TARGET_UUID));
            assertThrows(ForbiddenException.class, () -> adminSessionService.forceLogoutAll(operator(role), TARGET_UUID, "사유"));
            assertThrows(ForbiddenException.class, () -> adminSessionService.forceLogoutDevice(operator(role), TARGET_UUID, "device-1", "사유"));
        }
        verifyNoInteractions(tokenStore);

        adminSessionService.forceLogoutAll(operator(UserRoleCode.SYSTEM), TARGET_UUID, "사유");
        verify(tokenStore).deleteAll(new RefreshTokenStoreDto.DeleteRequest(TARGET_UUID, null));
    }

    private static RefreshTokenStoreDto.GetResponse session(String deviceId, Long issuedAt) {
        return new RefreshTokenStoreDto.GetResponse(
                TARGET_UUID, deviceId, 10L, "secret-refresh-" + deviceId, UserRoleCode.USER, UserStatusCode.NORMAL, issuedAt);
    }

    @Test
    @DisplayName("로그인 기기 목록은 최근 사용 순이며 deviceId·마지막 발급 시각만 돌려준다 (refresh 토큰 미노출)")
    void getSessions() {
        when(tokenStore.getAll(new RefreshTokenStoreDto.GetRequest(TARGET_UUID, null)))
                .thenReturn(List.of(session("old", 1_000L), session("legacy", null), session("new", 3_000L)));

        List<AdminSessionDto.SessionResponse> sessions = adminSessionService.getSessions(MANAGER, TARGET_UUID);

        assertEquals(List.of("new", "old", "legacy"), sessions.stream().map(AdminSessionDto.SessionResponse::deviceId).toList());
        assertEquals(LocalDateTime.ofInstant(Instant.ofEpochMilli(3_000L), ZoneId.systemDefault()), sessions.get(0).lastIssuedAt());
        assertNull(sessions.get(2).lastIssuedAt());
        // 응답 타입에 refresh 토큰 필드가 없다
        assertEquals(2, AdminSessionDto.SessionResponse.class.getRecordComponents().length);
    }

    @Test
    @DisplayName("모든 기기 강제 로그아웃은 대상 회원의 세션을 전부 삭제한다")
    void forceLogoutAll() {
        adminSessionService.forceLogoutAll(MANAGER, TARGET_UUID, "계정 도용 의심");

        verify(tokenStore).deleteAll(new RefreshTokenStoreDto.DeleteRequest(TARGET_UUID, null));
        verify(tokenStore, never()).delete(any());
    }

    @Test
    @DisplayName("특정 기기 강제 로그아웃은 그 기기 세션만 삭제한다")
    void forceLogoutDevice() {
        adminSessionService.forceLogoutDevice(MANAGER, TARGET_UUID, "device-1", "분실 신고");

        verify(tokenStore).delete(new RefreshTokenStoreDto.DeleteRequest(TARGET_UUID, "device-1"));
        verify(tokenStore, never()).deleteAll(any());
    }
}
