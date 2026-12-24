package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.AdminAccountLimitService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountLimitController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 권한별 인원 제한 조회·변경 API. 최고관리자(SYSTEM)만 쓸 수 있다 (AdminAccountLimitService 가 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 관리자 계정")
@RestController
@RequestMapping("/v1/admin/account-limit")
@RequiredArgsConstructor
public class AdminAccountLimitController {

    private final AdminAccountLimitService adminAccountLimitService;

    @Operation(summary = "관리자 인원 제한 조회", description = "권한별 최대 인원과 지금 인원을 돌려준다. null 은 제한 없음이다. 최고관리자만 할 수 있다 (다른 권한은 403).")
    @AdminActivity(code = "ADMIN_LIMIT_VIEW", name = "관리자 인원 제한 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<AdminAccountDto.LimitResponse>> getLimit() {
        return ResponseEntity.ok(NovaResponse.success(adminAccountLimitService.getLimit(UserContext.getUserInfo())));
    }

    @Operation(summary = "관리자 인원 제한 변경",
            description = "네 항목을 통째로 바꾼다. 최고관리자는 1~10명만 된다. 지금 인원보다 작게 줄여도 기존 관리자는 그대로이고, 추가·권한 변경·다시 사용만 막힌다(409 AUTH-409-08). 최고관리자만 할 수 있다 (다른 권한은 403).")
    @AdminActivity(code = "ADMIN_LIMIT_CHANGE", name = "관리자 인원 제한 변경")
    @PutMapping
    public ResponseEntity<NovaResponse<AdminAccountDto.LimitResponse>> updateLimit(
            @RequestBody @Valid NovaRequest<AdminAccountDto.LimitUpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminAccountLimitService.updateLimit(UserContext.getUserInfo(), request.body())));
    }
}
