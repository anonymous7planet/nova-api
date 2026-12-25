package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ServiceModeDto;
import com.nova.anonymousplanet.auth.member.service.ServiceModeService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : ServiceModeController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 내 이용 서비스 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 이용 서비스", description = "소개팅과 맞선 중 쓸 서비스를 고른다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members/me/service-mode")
@RequiredArgsConstructor
public class ServiceModeController {

    private final ServiceModeService serviceModeService;

    @Operation(summary = "내 이용 서비스", description = "지금 쓰는 서비스와, 내 나이에 고를 수 있는 서비스를 준다.")
    @GetMapping
    public ResponseEntity<NovaResponse<ServiceModeDto.ServiceModeResponse>> getServiceMode(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(serviceModeService.get(userId)));
    }

    @Operation(summary = "내 이용 서비스 변경", description = "나이에 맞지 않는 서비스면 400. 다음에 새로 뽑는 소개부터 반영되고, 이미 맺은 친구는 그대로다.")
    @PutMapping
    public ResponseEntity<NovaResponse<ServiceModeDto.ServiceModeResponse>> changeServiceMode(
            @Parameter(hidden = true) @CurrentUserId Long userId, @RequestBody @Valid NovaRequest<ServiceModeDto.ChangeRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(serviceModeService.change(userId, request.body().serviceMode())));
    }
}
