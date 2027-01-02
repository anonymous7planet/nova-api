package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : ChatDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 채팅 요청과 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record ChatDto() {

    @Schema(name = "ChatMessagesRequest", description = "대화 조회 조건. 둘 다 없으면 가장 최근 대화, 둘 다 있으면 after 만 쓴다")
    public record MessagesRequest(
            @Schema(description = "이 번호보다 앞의(지난) 대화", example = "120") Long before,
            @Schema(description = "이 번호보다 뒤의(새) 대화", example = "150") Long after,
            @Schema(description = "개수 (1~100)", example = "50", defaultValue = "50")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public MessagesRequest {
            size = size == null ? 50 : size;
        }
    }

    @Schema(name = "ChatSendRequest", description = "대화 보내기")
    public record SendRequest(
            @Schema(description = "내용 (1,000자까지)", example = "안녕하세요!", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.chat.content.required}")
            @Size(max = 1000, message = "{violation.chat.content.size}")
            String content
    ) {
        /** 대화 내용이 로그에 남지 않게 한다 */
        @Override
        public String toString() {
            return "SendRequest[content=***]";
        }
    }

    @Schema(name = "ChatSendImageRequest", description = "사진 보내기 (multipart/form-data)")
    public record SendImageRequest(
            @Schema(description = "사진 한 장 (JPEG·PNG, 10MB 까지)", requiredMode = Schema.RequiredMode.REQUIRED)
            MultipartFile file
    ) {
    }

    @Schema(name = "ChatReadRequest", description = "읽음 처리")
    public record ReadRequest(
            @Schema(description = "읽은 마지막 대화 번호", example = "150", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.chat.message.required}")
            Long messageId
    ) {
    }

    @Schema(name = "ChatMessageResponse", description = "대화 하나")
    public record MessageResponse(
            @Schema(description = "대화 번호. 클수록 나중 대화다", example = "150") Long messageId,
            @Schema(description = "내가 보냈는지", example = "true") boolean mine,
            @Schema(description = "내용. 바꾸지 않은 원래 글자이므로 HTML 로 넣지 않는다. 사진이면 null", example = "안녕하세요!")
            @JsonSerialize(using = PlainTextSerializer.class)
            String content,
            @Schema(description = "사진 주소. 글이면 null. 로그인 토큰을 함께 보내야 한다", example = "/api/member/v1/chat-rooms/1/messages/150/image") String imageUrl,
            @Schema(description = "보낸 일시", example = "2026-12-25 10:00:00") LocalDateTime sentAt
    ) {
        /** 대화 내용이 로그에 남지 않게 한다 */
        @Override
        public String toString() {
            return "MessageResponse[messageId=" + messageId + "]";
        }
    }

    @Schema(name = "ChatMessagesResponse", description = "대화 목록")
    public record MessagesResponse(
            @Schema(description = "대화. 항상 오래된 것부터") List<MessageResponse> messages,
            @Schema(description = "같은 방향(지난 대화 또는 새 대화)으로 더 있는지", example = "false") boolean hasMore,
            @Schema(description = "상대가 읽은 마지막 대화 번호. 아직 없으면 0", example = "149") long partnerReadMessageId,
            @Schema(description = "보낼 수 있는지. 친구를 삭제했으면 false", example = "true") boolean sendable,
            @Schema(description = "말이 없으면 대화가 끝나는 일시. 소개팅·맞선에서 친구인 동안만") LocalDateTime endsAt,
            @Schema(description = "내가 답할 차례인지. endsAt 이 없으면 false") boolean myTurn
    ) {
    }

    @Schema(name = "ChatRoomListRequest", description = "채팅방 목록 조건")
    public record RoomsRequest(
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 비우면 DATING", example = "DATING", defaultValue = "DATING") MemberModeCode mode
    ) {
        public RoomsRequest {
            mode = mode == null ? MemberModeCode.DATING : mode;
        }
    }

    @Schema(name = "ChatRoomResponse", description = "채팅방")
    public record RoomResponse(
            @Schema(description = "채팅방 번호", example = "1") Long roomId,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선)", example = "DATING") MemberModeCode mode,
            @Schema(description = "상대 회원") RecommendationDto.CardResponse member,
            @Schema(description = "마지막 대화. 아직 없으면 null") MessageResponse lastMessage,
            @Schema(description = "마지막 대화 일시. 아직 없으면 친구가 된 일시", example = "2026-12-25 10:00:00") LocalDateTime lastActiveAt,
            @Schema(description = "안 읽은 대화 수", example = "3") long unreadCount,
            @Schema(description = "보낼 수 있는지. 친구를 삭제했으면 false", example = "true") boolean sendable,
            @Schema(description = "말이 없으면 대화가 끝나는 일시. 소개팅·맞선에서 친구인 동안만", example = "2027-01-08 10:00:00") LocalDateTime endsAt,
            @Schema(description = "내가 답할 차례인지. endsAt 이 없으면 false", example = "true") boolean myTurn
    ) {
    }
}
