package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.FriendDto;
import com.nova.anonymousplanet.auth.member.service.FriendService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : FriendRequestController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "친구 요청", description = "소개된 회원에게 친구 요청을 보내고 답한다. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/friend-requests")
@RequiredArgsConstructor
public class FriendRequestController {

    private final FriendService friendService;

    @Operation(summary = "친구 요청 보내기",
            description = "나에게 소개된 회원에게 한 번만 보낼 수 있다. 친구였다가 삭제한 회원에게는 다시 한 번 보낼 수 있다. 상대도 나에게 요청했으면 바로 친구가 된다(status=ACCEPTED). "
                    + "소개되지 않았거나 정지·탈퇴했거나 차단·신고한 사이면 404(AUTH-404-01), 이미 보냈거나 친구였으면 409(AUTH-409-13). "
                    + "친구찾기(mode=FRIEND)는 모임이 생길 때까지 보낼 수 없어 404(AUTH-404-01)다.")
    @PostMapping
    public ResponseEntity<NovaResponse<FriendDto.CreateResponse>> request(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<FriendDto.CreateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(friendService.request(userId, request.body().mode(), request.body().userUuid())));
    }

    @Operation(summary = "친구 요청 목록",
            description = "나중에 보낸 것부터 돌려준다. 받은 요청은 아직 답할 수 있는 것만, 보낸 요청은 취소하지 않은 것만 최대 100개 나온다. 거절당한 요청은 7일이 지날 때까지 대기 중(PENDING)으로 나온다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<FriendDto.RequestResponse>>> getRequests(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ParameterObject @ModelAttribute @Valid FriendDto.ListRequest request) {
        return ResponseEntity.ok(NovaResponse.success(friendService.getRequests(userId, request.mode(), request.direction())));
    }

    @Operation(summary = "친구 요청 수락", description = "받은 사람만 할 수 있다. 이미 답했거나 7일이 지났으면 409(AUTH-409-14), 내가 받은 요청이 아니면 404(AUTH-404-06), 볼 수 없게 된 회원이면 404(AUTH-404-01).")
    @PostMapping("/{requestId}/accept")
    public ResponseEntity<NovaResponse<Void>> accept(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "요청 번호", example = "1") @PathVariable Long requestId) {
        friendService.accept(userId, requestId);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "친구 요청 거절", description = "받은 사람만 할 수 있다. 상대에게 알리지 않는다. 이미 답했거나 7일이 지났으면 409(AUTH-409-14), 내가 받은 요청이 아니면 404(AUTH-404-06).")
    @PostMapping("/{requestId}/reject")
    public ResponseEntity<NovaResponse<Void>> reject(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "요청 번호", example = "1") @PathVariable Long requestId) {
        friendService.reject(userId, requestId);
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "친구 요청 취소", description = "보낸 사람만 할 수 있다. 취소한 뒤에도 같은 회원에게 다시 보낼 수 없다. 친구가 됐거나 7일이 지났으면 409(AUTH-409-14), 내가 보낸 요청이 아니면 404(AUTH-404-06).")
    @DeleteMapping("/{requestId}")
    public ResponseEntity<NovaResponse<Void>> cancel(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "요청 번호", example = "1") @PathVariable Long requestId) {
        friendService.cancel(userId, requestId);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
