package com.nova.anonymousplanet.member.controller.v1;

import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.member.dto.v1.SignupApprovalDto;
import com.nova.anonymousplanet.member.service.SignupApprovalService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : SignupApprovalController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 내 가입 승인 상태 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 가입 승인", description = "승인 상태를 보고, 반려됐으면 다시 신청한다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members/me/approval")
@RequiredArgsConstructor
public class SignupApprovalController {

    private final SignupApprovalService signupApprovalService;

    @Operation(summary = "내 가입 승인 상태", description = "다시 신청은 POST. 30일·영구 반려면 409(MEMBER-409-23).")
    @GetMapping
    public ResponseEntity<NovaResponse<SignupApprovalDto.MyApproval>> getMyApproval(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.getMyApproval(userId)));
    }

    @Operation(summary = "가입 승인 다시 신청", description = "반려됐을 때 프로필·사진을 고친 뒤 부른다. 반려 상태가 아니면 아무것도 바뀌지 않는다. 바뀐 상태를 돌려준다.")
    @PostMapping
    public ResponseEntity<NovaResponse<SignupApprovalDto.MyApproval>> reapply(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.reapply(userId)));
    }

    @Operation(summary = "영구 반려 이의", description = "영구 반려를 받은 지 30일 안에 한 번만 낼 수 있다. 아니면 409(MEMBER-409-24).")
    @PostMapping("/appeal")
    public ResponseEntity<NovaResponse<SignupApprovalDto.MyApproval>> appeal(@Parameter(hidden = true) @CurrentUserId Long userId,
                                                                            @RequestBody @Valid NovaRequest<SignupApprovalDto.AppealRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(signupApprovalService.appeal(userId, request.body().content())));
    }
}
