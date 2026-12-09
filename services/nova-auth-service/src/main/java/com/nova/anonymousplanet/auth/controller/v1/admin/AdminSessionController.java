package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminSessionDto;
import com.nova.anonymousplanet.auth.service.AdminSessionService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminSessionController
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 관리자 회원 세션 관리 API (ADMIN·MANAGER 전용, NovaAdminAccessInterceptor가 검사)
 *               gateway 기준 경로: /api/auth/v1/admin/users/{userUuid}/...
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      최초 생성
 * ==============================================
 */
@RestController
@RequestMapping("/v1/admin/users/{userUuid}")
@RequiredArgsConstructor
public class AdminSessionController {

    private final AdminSessionService adminSessionService;

    /**
     * 로그인된 기기 목록 조회
     */
    @GetMapping("/sessions")
    public ResponseEntity<NovaResponse<List<AdminSessionDto.SessionResponse>>> getSessions(@PathVariable String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminSessionService.getSessions(userUuid)));
    }

    /**
     * 모든 기기 강제 로그아웃
     */
    @PostMapping("/logout")
    public ResponseEntity<NovaResponse<Void>> forceLogoutAll(
            @PathVariable String userUuid,
            @RequestBody @Valid NovaRequest<AdminSessionDto.ForceLogoutRequest> request) {
        adminSessionService.forceLogoutAll(currentAdminUuid(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }

    /**
     * 특정 기기 강제 로그아웃
     */
    @PostMapping("/sessions/{deviceId}/logout")
    public ResponseEntity<NovaResponse<Void>> forceLogoutDevice(
            @PathVariable String userUuid,
            @PathVariable String deviceId,
            @RequestBody @Valid NovaRequest<AdminSessionDto.ForceLogoutRequest> request) {
        adminSessionService.forceLogoutDevice(currentAdminUuid(), userUuid, deviceId, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }

    // 인터셉터를 통과했으므로 사용자 정보는 항상 있다
    private static String currentAdminUuid() {
        UserInfo userInfo = UserContext.getUserInfo();
        return userInfo != null ? userInfo.userUuid() : null;
    }
}
