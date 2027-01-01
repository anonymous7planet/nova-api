package com.nova.anonymousplanet.member.controller.v1;

import org.springframework.web.bind.annotation.PutMapping;
import com.nova.anonymousplanet.member.dto.v1.NotificationDto;
import com.nova.anonymousplanet.member.service.NotificationService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : NotificationController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림함 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "알림함", description = "친구 요청, 새 채팅, 오늘의 소개, 가입 승인 결과, 제재 알림과 알림 설정. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "알림 목록", description = "최근 것부터 준다. 90일이 지난 알림은 지워진다. 새 채팅은 채팅방마다 안 읽은 알림이 하나만 생기고, 채팅방을 읽으면 읽음이 된다. 가입 승인 대기 중에도 볼 수 있다.")
    @GetMapping
    public ResponseEntity<NovaResponse<NotificationDto.ListResponse>> getNotifications(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ParameterObject @ModelAttribute @Valid NotificationDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(notificationService.getNotifications(userId, request)));
    }

    @Operation(summary = "알림 읽음 처리", description = "보낸 번호까지 모두 읽은 것으로 한다. mode 를 넣으면 그 모드의 알림과 계정 알림만 읽는다.")
    @PostMapping("/read")
    public ResponseEntity<NovaResponse<Void>> read(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<NotificationDto.ReadRequest> request) {
        notificationService.read(userId, request.body().notificationId(), request.body().mode());
        return ResponseEntity.ok(NovaResponse.success());
    }

    @Operation(summary = "알림 설정 조회", description = "바꾼 적이 없으면 모두 켜져 있다.")
    @GetMapping("/settings")
    public ResponseEntity<NovaResponse<NotificationDto.Settings>> getSettings(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(notificationService.getSettings(userId)));
    }

    @Operation(summary = "알림 설정 변경", description = "네 가지를 모두 보낸다. 끈 종류의 알림은 알림함에도 쌓이지 않는다.")
    @PutMapping("/settings")
    public ResponseEntity<NovaResponse<NotificationDto.Settings>> changeSettings(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<NotificationDto.Settings> request) {
        return ResponseEntity.ok(NovaResponse.success(notificationService.changeSettings(userId, request.body())));
    }
}
