package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.FriendRequestDirectionCode;
import com.nova.anonymousplanet.auth.member.constant.FriendRequestStatusCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import com.nova.anonymousplanet.auth.member.constant.MemberModeCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : FriendDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청·친구 목록 요청과 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record FriendDto() {

    @Schema(description = "친구 요청 보내기")
    public record CreateRequest(
            @Schema(description = "나에게 소개된 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @NotBlank(message = "{violation.friend.target.required}")
            @Size(max = 40, message = "{violation.friend.target.size}")
            String userUuid,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 비우면 DATING", example = "DATING", defaultValue = "DATING") MemberModeCode mode
    ) {
        public CreateRequest {
            mode = mode == null ? MemberModeCode.DATING : mode;
        }
    }

    @Schema(description = "친구 요청 목록 조건")
    public record ListRequest(
            @Schema(description = "방향 (RECEIVED: 받은 요청, SENT: 보낸 요청)", example = "RECEIVED", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.friend.direction.required}")
            FriendRequestDirectionCode direction,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 비우면 DATING", example = "DATING", defaultValue = "DATING") MemberModeCode mode
    ) {
        public ListRequest {
            mode = mode == null ? MemberModeCode.DATING : mode;
        }
    }

    @Schema(description = "어느 모드의 친구인지")
    public record ModeRequest(
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선). 비우면 DATING", example = "DATING", defaultValue = "DATING") MemberModeCode mode
    ) {
        public ModeRequest {
            mode = mode == null ? MemberModeCode.DATING : mode;
        }
    }

    @Schema(description = "친구 요청을 보낸 결과")
    public record CreateResponse(
            @Schema(description = "요청 번호", example = "1") Long requestId,
            @Schema(description = "PENDING: 답을 기다림, ACCEPTED: 상대도 나에게 요청해서 바로 친구가 됨", example = "PENDING") FriendRequestStatusCode status
    ) {
    }

    @Schema(description = "친구 요청")
    public record RequestResponse(
            @Schema(description = "요청 번호", example = "1") Long requestId,
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선)", example = "DATING") MemberModeCode mode,
            @Schema(description = "상대 회원") RecommendationDto.CardResponse member,
            @Schema(description = "상태 (PENDING: 대기 중, ACCEPTED: 친구가 됨, ENDED: 종료). 받은 요청은 항상 PENDING", example = "PENDING") FriendRequestStatusCode status,
            @Schema(description = "요청 일시", example = "2026-12-25 10:00:00") LocalDateTime requestedAt,
            @Schema(description = "답할 수 있는 마지막 일시. 이때부터 종료된다", example = "2027-01-01 10:00:00") LocalDateTime expiresAt
    ) {
    }

    @Schema(description = "친구")
    public record FriendResponse(
            @Schema(description = "모드 (FRIEND: 친구찾기, DATING: 소개팅/맞선)", example = "DATING") MemberModeCode mode,
            @Schema(description = "친구 회원") RecommendationDto.CardResponse member,
            @Schema(description = "친구가 된 일시", example = "2026-12-25 10:00:00") LocalDateTime friendsSince
    ) {
    }
}
