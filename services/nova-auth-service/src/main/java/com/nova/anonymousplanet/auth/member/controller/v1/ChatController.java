package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ChatDto;
import com.nova.anonymousplanet.auth.member.service.ChatService;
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
 * fileName : ChatController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "채팅", description = "친구끼리 글을 주고받는다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/chat-rooms")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "채팅방 목록", description = "최근에 대화한 순서다. 친구가 되면 자동으로 생기고, 차단하거나 신고하면 양쪽 모두에게서 사라진다. 정지된 회원의 채팅방은 풀릴 때까지 나오지 않는다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<ChatDto.RoomResponse>>> getRooms(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(chatService.getRooms(userId)));
    }

    @Operation(summary = "대화 보기", description = "조건이 없으면 최근 대화, before 는 지난 대화, after 는 새 대화다. 내 채팅방이 아니거나 사라졌으면 404(AUTH-404-07).")
    @GetMapping("/{roomId}/messages")
    public ResponseEntity<NovaResponse<ChatDto.MessagesResponse>> getMessages(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "채팅방 번호", example = "1") @PathVariable Long roomId,
            @ParameterObject @ModelAttribute @Valid ChatDto.MessagesRequest request) {
        return ResponseEntity.ok(NovaResponse.success(chatService.getMessages(userId, roomId, request)));
    }

    @Operation(summary = "대화 보내기", description = "친구를 끊었으면 409(AUTH-409-17).")
    @PostMapping("/{roomId}/messages")
    public ResponseEntity<NovaResponse<ChatDto.MessageResponse>> send(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "채팅방 번호", example = "1") @PathVariable Long roomId,
            @RequestBody @Valid NovaRequest<ChatDto.SendRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(chatService.send(userId, roomId, request.body().content())));
    }

    @Operation(summary = "읽음 처리", description = "이 대화까지 읽은 것으로 한다. 이미 더 뒤까지 읽었으면 그대로다.")
    @PostMapping("/{roomId}/read")
    public ResponseEntity<NovaResponse<Void>> read(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "채팅방 번호", example = "1") @PathVariable Long roomId,
            @RequestBody @Valid NovaRequest<ChatDto.ReadRequest> request) {
        chatService.read(userId, roomId, request.body().messageId());
        return ResponseEntity.ok(NovaResponse.success());
    }
}
