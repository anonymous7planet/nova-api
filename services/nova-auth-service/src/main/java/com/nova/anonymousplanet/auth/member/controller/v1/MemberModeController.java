package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberModeDto;
import com.nova.anonymousplanet.auth.member.service.MemberModeService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : MemberModeController
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 내 모드 조회와 켜기·끄기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 모드", description = "친구찾기와 소개팅/맞선을 따로 켜고 끈다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members/me/modes")
@RequiredArgsConstructor
public class MemberModeController {

    private final MemberModeService memberModeService;

    @Operation(summary = "내 모드", description = "켜 둔 모드와, 소개팅/맞선에서 고를 수 있는 서비스, 서비스마다 더 채워야 하는 항목을 준다.")
    @GetMapping
    public ResponseEntity<NovaResponse<MemberModeDto.ModesResponse>> getModes(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(memberModeService.get(userId)));
    }

    @Operation(summary = "모드 켜기·끄기", description = "끄면 새 소개만 멈추고 친구와 채팅은 남는다. 성별이 남성·여성이 아닌 회원이 소개팅/맞선을 켜거나, 나이에 맞지 않는 서비스를 고르거나, 필수 항목이 모자라거나, 켜져 있는 마지막 모드를 끄면 400.")
    @PutMapping("/{mode}")
    public ResponseEntity<NovaResponse<MemberModeDto.ModesResponse>> changeMode(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선)", example = "DATING") @PathVariable MemberModeCode mode,
            @RequestBody @Valid NovaRequest<MemberModeDto.ChangeRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(memberModeService.change(userId, mode, request.body())));
    }
}
