package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.member.dto.v1.DatingApplicationDto;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.service.MatchApplicationService;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 내 맞선 신청 API */
@Tag(name = "내 맞선 신청", description = "맞선을 신청하고 상태를 본다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members/me/match-application")
@RequiredArgsConstructor
public class MatchApplicationController {

    private final MatchApplicationService matchApplicationService;

    @Operation(summary = "내 맞선 신청 상태")
    @GetMapping
    public ResponseEntity<NovaResponse<DatingApplicationDto.MyApplication>> getMine(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(matchApplicationService.getMine(userId)));
    }

    @Operation(summary = "맞선 신청", description = "가입이 승인된 만 24세 이상 회원이 필수 항목(사진 5장)과 이상형을 채우고 신청한다. 신청하면 소개팅이 바로 멈춘다. 지금은 닫혀 있어 409(MEMBER-409-30).")
    @PostMapping
    public ResponseEntity<NovaResponse<DatingApplicationDto.MyApplication>> request(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(matchApplicationService.request(userId)));
    }

    @Operation(summary = "맞선 신청 취소", description = "심사 중인 신청만 취소할 수 있다.")
    @DeleteMapping
    public ResponseEntity<NovaResponse<DatingApplicationDto.MyApplication>> cancel(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(matchApplicationService.cancel(userId)));
    }

    @Operation(summary = "영구 반려 이의", description = "영구 반려를 받은 지 30일 안에 한 번만 낼 수 있다.")
    @PostMapping("/appeal")
    public ResponseEntity<NovaResponse<DatingApplicationDto.MyApplication>> appeal(@Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<SignupApprovalDto.AppealRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(matchApplicationService.appeal(userId, request.body().content())));
    }
}
