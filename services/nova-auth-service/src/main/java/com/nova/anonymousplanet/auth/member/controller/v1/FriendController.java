package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.FriendDto;
import com.nova.anonymousplanet.auth.member.service.FriendService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : FriendController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 목록 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "친구", description = "친구 목록과 친구 삭제. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/friends")
@RequiredArgsConstructor
public class FriendController {

    private final FriendService friendService;

    @Operation(summary = "친구 목록", description = "모드마다 따로다. 최근에 친구가 된 순서다. 정지된 회원은 풀릴 때까지 나오지 않는다. 프로필은 GET /v1/recommendations/{userUuid} 로 본다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<FriendDto.FriendResponse>>> getFriends(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ParameterObject @ModelAttribute @Valid FriendDto.ModeRequest request) {
        return ResponseEntity.ok(NovaResponse.success(friendService.getFriends(userId, request.mode())));
    }

    @Operation(summary = "친구 삭제", description = "이 모드의 친구만 삭제하고 다른 모드의 친구는 그대로다. 상대에게 알리지 않는다. 대화는 볼 수만 있다. 나중에 서로 다시 요청할 수 있고, 다시 친구가 되면 예전 채팅방을 이어서 쓴다. 친구가 아니면 그대로 200, 없는 회원이면 404(AUTH-404-01).")
    @DeleteMapping("/{userUuid}")
    public ResponseEntity<NovaResponse<Void>> unfriend(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "삭제할 친구의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @PathVariable @Size(max = 40) String userUuid,
            @ParameterObject @ModelAttribute @Valid FriendDto.ModeRequest request) {
        friendService.unfriend(userId, request.mode(), userUuid);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
