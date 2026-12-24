package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.BlockDto;
import com.nova.anonymousplanet.auth.member.service.UserBlockService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : UserBlockController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "회원 차단", description = "차단하면 서로 소개되지 않고 프로필도 볼 수 없다. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/blocks")
@RequiredArgsConstructor
public class UserBlockController {

    private final UserBlockService userBlockService;

    @Operation(summary = "차단한 회원 목록", description = "나중에 차단한 회원부터 돌려준다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<BlockDto.BlockResponse>>> getBlocks(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(userBlockService.getBlocks(userId)));
    }

    @Operation(summary = "회원 차단", description = "상대에게는 알리지 않는다. 이미 차단했으면 그대로 200. 본인이면 400(AUTH-400-14), 없는 회원이면 404(AUTH-404-01).")
    @PostMapping
    public ResponseEntity<NovaResponse<Void>> block(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<BlockDto.CreateRequest> request) {
        userBlockService.block(userId, request.body().userUuid());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "차단 해제", description = "차단하지 않은 회원이면 그대로 200. 없는 회원이면 404(AUTH-404-01).")
    @DeleteMapping("/{userUuid}")
    public ResponseEntity<NovaResponse<Void>> unblock(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "차단을 풀 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @PathVariable @Size(max = 40) String userUuid) {
        userBlockService.unblock(userId, userUuid);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
