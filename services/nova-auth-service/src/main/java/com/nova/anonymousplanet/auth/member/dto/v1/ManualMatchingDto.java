package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : ManualMatchingDto
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 수동 매칭 API 의 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public record ManualMatchingDto() {

    @Schema(name = "ManualMatchingPageRequest", description = "후보 목록과 수동 매칭 기록의 페이지")
    public record PageRequest(
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public PageRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(name = "ManualMatchingCreateRequest", description = "두 회원을 서로에게 소개하는 요청")
    public record CreateRequest(
            @Schema(description = "먼저 고른 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.manualMatching.member.required}")
            @Size(max = 40, message = "{violation.manualMatching.member.size}")
            String userUuid,
            @Schema(description = "후보 목록에서 고른 회원의 uuid", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.manualMatching.member.required}")
            @Size(max = 40, message = "{violation.manualMatching.member.size}")
            String targetUserUuid,
            @Schema(description = "고른 이유 (최대 500자). 관리자만 본다", example = "관심사와 결혼 시기가 잘 맞음", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.manualMatching.reason.required}")
            @Size(max = 500, message = "{violation.manualMatching.reason.size}")
            String reason
    ) {
        public CreateRequest {
            reason = reason == null ? null : reason.trim();
        }
    }

    @Schema(name = "ManualMatchingCandidateResponse", description = "이어 줄 수 있는 회원")
    public record CandidateResponse(
            @Schema(description = "회원 uuid", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "만 나이", example = "31") Integer age,
            @Schema(description = "사는 시/도", example = "서울") String city,
            @Schema(description = "점수와 근거") ScoreResponse score,
            @Schema(description = "둘 중 한쪽에게 이미 소개된 사이인지. true 이면 소개받지 못한 쪽에만 새로 소개된다", example = "false") boolean introduced
    ) {
    }

    @Schema(name = "ManualMatchingScoreResponse", description = "소개 점수와 근거. 관심사부터 생활 습관까지의 만점은 소개 점수 비율과 같다")
    public record ScoreResponse(
            @Schema(description = "총점 (0~100)", example = "82") int total,
            @Schema(description = "관심사 점수", example = "30") int hobby,
            @Schema(description = "나이 점수", example = "22") int age,
            @Schema(description = "사는 곳 점수", example = "20") int region,
            @Schema(description = "생활 습관 점수", example = "10") int lifestyle,
            @Schema(description = "설문 점수 (0~100). 함께 답한 문항이 5개보다 적으면 총점에 들어가지 않는다", example = "75") int survey,
            @Schema(description = "함께 답한 설문 문항 수", example = "12") int surveyCount
    ) {
    }

    @Schema(name = "ManualMatchingResponse", description = "수동 매칭 기록과 지금까지의 결과")
    public record MatchingResponse(
            @Schema(description = "수동 매칭 번호", example = "1") Long manualMatchingId,
            @Schema(description = "이어 준 두 회원. 먼저 고른 회원부터") List<MemberResponse> members,
            @Schema(description = "이어 줄 때의 점수 (0~100)", example = "82") int score,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "고른 이유. HTML 이 아닌 일반 글자. 둘 중 한 명의 개인정보를 지웠으면 null", example = "관심사와 결혼 시기가 잘 맞음") String reason,
            @Schema(description = "친구가 된 적이 있는지", example = "false") boolean friends,
            @Schema(description = "이어 준 관리자의 아이디", example = "manager01") String matchedBy,
            @Schema(description = "이어 준 일시", example = "2026-12-26 10:00:00") LocalDateTime matchedAt
    ) {
    }

    @Schema(name = "ManualMatchingMemberResponse", description = "이어 준 회원과 반응")
    public record MemberResponse(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임. 개인정보를 지운 회원이면 null", example = "별빛여행자") String nickname,
            @Schema(description = "이번에 상대를 소개받았는지. 예전에 이미 소개받았으면 false", example = "true") boolean introduced,
            @Schema(description = "이번 소개로 상대의 프로필을 봤는지", example = "true") boolean viewed,
            @Schema(description = "상대에게 친구 요청을 보낸 적이 있는지", example = "false") boolean requested
    ) {
    }
}
