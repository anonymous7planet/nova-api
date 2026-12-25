package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : MemberMemoDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 운영 메모 요청·응답. 관리자 API 에서만 쓴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record MemberMemoDto() {

    @Schema(name = "MemberMemoPageRequest", description = "회원 메모 목록 조건")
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

    @Schema(name = "MemberMemoCreateRequest", description = "회원 메모 쓰기 요청")
    public record CreateRequest(
            @Schema(description = "내용 (최대 500자). 쓴 뒤에는 고칠 수 없다", example = "12월 20일 사진 교체 안내함", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank(message = "{violation.memo.content.required}")
            @Size(max = 500, message = "{violation.memo.content.size}")
            String content
    ) {
        public CreateRequest {
            content = content == null ? null : content.trim();
        }
    }

    @Schema(name = "MemberMemoResponse", description = "회원 메모")
    public record MemoResponse(
            @Schema(description = "메모 번호", example = "1") Long memoId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용. HTML 이 아닌 일반 글자이므로 글자로만 보여 준다", example = "12월 20일 사진 교체 안내함") String content,
            @Schema(description = "쓴 관리자의 아이디", example = "manager01") String writtenBy,
            @Schema(description = "쓴 일시", example = "2026-12-25 10:00:00") LocalDateTime writtenAt,
            @Schema(description = "지금 로그인한 관리자가 지울 수 있는지 (쓴 사람이거나 최고관리자)", example = "true") boolean deletable
    ) {
    }
}
