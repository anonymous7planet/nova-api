package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : NotificationDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 알림함 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record NotificationDto() {

    @Schema(name = "NotificationSearchRequest", description = "알림 조회 조건")
    public record SearchRequest(
            @Schema(description = "이 번호보다 앞의(지난) 알림. 비우면 가장 최근 알림부터", example = "120") Long before,
            @Schema(description = "개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 넣으면 그 모드의 알림과 계정 알림만, 비우면 전부", example = "DATING") MemberModeCode mode
    ) {
        public SearchRequest {
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "NotificationReadRequest", description = "알림 읽음 처리")
    public record ReadRequest(
            @Schema(description = "읽은 가장 최근 알림 번호. 이 번호까지 모두 읽은 것으로 한다", example = "150", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.notification.required}")
            Long notificationId,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 넣으면 그 모드의 알림과 계정 알림만, 비우면 전부", example = "DATING") MemberModeCode mode
    ) {
    }

    @Schema(name = "NotificationResponse", description = "알림 하나. 문장은 종류를 보고 앱이 만든다")
    public record NotificationResponse(
            @Schema(description = "알림 번호. 클수록 나중 알림이다", example = "150") Long notificationId,
            @Schema(description = "종류 코드 (FRIEND_REQUEST_RECEIVED, FRIEND_ACCEPTED, SIGNUP_APPROVED, SIGNUP_REJECTED, DATING_APPROVED, DATING_REJECTED, SANCTIONED, INQUIRY_ANSWERED, NEW_RECOMMENDATION, NEW_CHAT, TODAY_RECOMMENDATION, TODAY_SURVEY)", example = "FRIEND_ACCEPTED") NotificationTypeCode type,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 제재·문의·가입 승인 같은 계정 알림은 null", example = "DATING") MemberModeCode mode,
            @Schema(description = "상대 회원. 친구·소개 알림에만 있고 나머지는 null") RecommendationDto.CardResponse member,
            @Schema(description = "관련 번호. 받은 요청은 친구 요청 번호, 수락과 새 채팅은 채팅방 번호, 제재는 제재 번호, 나머지는 null", example = "1") Long referenceId,
            @Schema(description = "읽었는지", example = "false") boolean read,
            @Schema(description = "알림이 생긴 일시", example = "2026-12-25 10:00:00") LocalDateTime notifiedAt
    ) {
    }

    @Schema(name = "NotificationListResponse", description = "알림함")
    public record ListResponse(
            @Schema(description = "알림. 최근 것부터") List<NotificationResponse> notifications,
            @Schema(description = "안 읽은 알림 전체 수", example = "3") long unreadCount,
            @Schema(description = "지난 알림을 더 볼 때 before 에 넣을 번호. 더 없으면 null", example = "131") Long nextBefore
    ) {
    }

    @Schema(name = "NotificationSettings", description = "알림 종류별 받기. 계정 알림(가입 승인, 제재, 문의 답변)은 끌 수 없다")
    public record Settings(
            @Schema(description = "모임", example = "true") @NotNull(message = "{violation.notification.setting.required}") Boolean meeting,
            @Schema(description = "친구·채팅", example = "true") @NotNull(message = "{violation.notification.setting.required}") Boolean friendChat,
            @Schema(description = "소개", example = "true") @NotNull(message = "{violation.notification.setting.required}") Boolean introduction,
            @Schema(description = "안내", example = "true") @NotNull(message = "{violation.notification.setting.required}") Boolean notice
    ) {
    }
}
