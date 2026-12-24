package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.activity.AdminActivity;
import com.nova.anonymousplanet.auth.dto.v1.AdminSessionDto;
import com.nova.anonymousplanet.auth.service.AdminSessionService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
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
 * 2026-12-22      Jinhong Min      전체 강제 로그아웃 주소를 /sessions/logout 으로 정리
 * 2026-12-22      Jinhong Min      경로 값 길이 제한(@Size) 추가 (회원 uuid 40자, 기기 ID 128자)
 * ==============================================
 */
@Tag(name = "관리자 - 세션", description = "회원의 로그인 기기 조회와 강제 로그아웃. 관리자 권한이 필요하다")
@RestController
@RequestMapping("/v1/admin/users/{userUuid}")
@RequiredArgsConstructor
public class AdminSessionController {

    private final AdminSessionService adminSessionService;

    /**
     * 로그인된 기기 목록 조회
     */
    @Operation(summary = "로그인 기기 목록 조회", description = "회원이 로그인한 기기 ID와 마지막 발급 시각을 돌려준다. 토큰 값은 내보내지 않는다.")
    @AdminActivity(code = "SESSION_LIST", name = "로그인 기기 목록 조회")
    @GetMapping("/sessions")
    public ResponseEntity<NovaResponse<List<AdminSessionDto.SessionResponse>>> getSessions(
            @Parameter(description = "대상 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(adminSessionService.getSessions(userUuid)));
    }

    /**
     * 모든 기기 강제 로그아웃
     */
    @Operation(summary = "모든 기기 강제 로그아웃", description = "회원의 모든 기기 로그인 세션을 삭제한다. 사유는 기록용으로 필수다.")
    @AdminActivity(code = "SESSION_LOGOUT_ALL", name = "모든 기기 강제 로그아웃")
    @PostMapping("/sessions/logout")
    public ResponseEntity<NovaResponse<Void>> forceLogoutAll(
            @Parameter(description = "대상 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<AdminSessionDto.ForceLogoutRequest> request) {
        adminSessionService.forceLogoutAll(currentAdminUuid(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }

    /**
     * 특정 기기 강제 로그아웃
     */
    @Operation(summary = "특정 기기 강제 로그아웃", description = "회원의 한 기기 로그인 세션만 삭제한다. 사유는 기록용으로 필수다.")
    @AdminActivity(code = "SESSION_LOGOUT", name = "특정 기기 강제 로그아웃")
    @PostMapping("/sessions/{deviceId}/logout")
    public ResponseEntity<NovaResponse<Void>> forceLogoutDevice(
            @Parameter(description = "대상 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "강제 로그아웃할 기기 ID", example = "device-1234") @PathVariable @Size(max = 128) String deviceId,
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
