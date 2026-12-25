package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : AdminCodeDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공통 코드 관리 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminCodeDto() {

    @Schema(description = "공통 코드 목록 조건")
    public record SearchRequest(
            @Schema(description = "그룹. 비우면 모든 그룹", example = "REGION")
            @Size(max = 20)
            String groupCode
    ) {
    }

    /** 코드 ID·그룹 모양. DB 는 대소문자를 구분하지 않으므로 대문자로 통일한다 */
    private static final String CODE_PATTERN = "[A-Z][A-Z0-9_]*";
    /** 줄바꿈 같은 제어 문자를 막는다 */
    private static final String NAME_PATTERN = "\\P{Cntrl}*";

    @Schema(description = "공통 코드 추가")
    public record CreateRequest(
            @Schema(description = "코드 ID. 대문자로 시작하는 대문자·숫자·밑줄 20자 이하. 만든 뒤 바꿀 수 없다", example = "REGION_SEOUL")
            @NotBlank(message = "{violation.code.id.required}")
            @Size(max = 20, message = "{violation.code.id.size}")
            @Pattern(regexp = CODE_PATTERN, message = "{violation.code.id.pattern}")
            String codeId,
            @Schema(description = "그룹. 모양은 코드 ID 와 같다. 만든 뒤 바꿀 수 없다", example = "REGION")
            @NotBlank(message = "{violation.code.group.required}")
            @Size(max = 20, message = "{violation.code.id.size}")
            @Pattern(regexp = CODE_PATTERN, message = "{violation.code.id.pattern}")
            String groupCode,
            @Schema(description = "상위 코드 ID. 같은 그룹이어야 한다. 최상위 코드면 비운다", example = "REGION_KOREA")
            @Size(max = 20, message = "{violation.code.id.size}")
            String parentCodeId,
            @Schema(description = "한국어 이름", example = "서울")
            @NotBlank(message = "{violation.code.name.required}")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String name,
            @Schema(description = "영어 이름", example = "Seoul")
            @NotBlank(message = "{violation.code.name.required}")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameEn,
            @Schema(description = "일본어 이름. 비우면 한국어로 보인다", example = "ソウル")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameJa,
            @Schema(description = "중국어 이름. 비우면 한국어로 보인다", example = "首尔")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameZh,
            @Schema(description = "순서 (0~9999). 작은 수가 먼저 나온다", example = "1")
            @NotNull(message = "{violation.code.sortOrder.required}")
            @Min(value = 0, message = "{violation.code.sortOrder.range}")
            @Max(value = 9999, message = "{violation.code.sortOrder.range}")
            Integer sortOrder
    ) {
        public CreateRequest {
            parentCodeId = blankToNull(parentCodeId);
            nameJa = blankToNull(nameJa);
            nameZh = blankToNull(nameZh);
        }
    }

    @Schema(description = "공통 코드 수정. 이름과 순서를 통째로 바꾼다")
    public record UpdateRequest(
            @Schema(description = "한국어 이름", example = "서울")
            @NotBlank(message = "{violation.code.name.required}")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String name,
            @Schema(description = "영어 이름", example = "Seoul")
            @NotBlank(message = "{violation.code.name.required}")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameEn,
            @Schema(description = "일본어 이름. 비우면 한국어로 보인다", example = "ソウル")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameJa,
            @Schema(description = "중국어 이름. 비우면 한국어로 보인다", example = "首尔")
            @Size(max = 50, message = "{violation.code.name.size}")
            @Pattern(regexp = NAME_PATTERN, message = "{violation.code.name.pattern}")
            String nameZh,
            @Schema(description = "순서 (0~9999). 작은 수가 먼저 나온다", example = "1")
            @NotNull(message = "{violation.code.sortOrder.required}")
            @Min(value = 0, message = "{violation.code.sortOrder.range}")
            @Max(value = 9999, message = "{violation.code.sortOrder.range}")
            Integer sortOrder
    ) {
        public UpdateRequest {
            nameJa = blankToNull(nameJa);
            nameZh = blankToNull(nameZh);
        }
    }

    @Schema(description = "공통 코드 숨김·다시 표시")
    public record VisibilityRequest(
            @Schema(description = "true 면 표시, false 면 숨김", example = "false")
            @NotNull(message = "{violation.code.visible.required}")
            Boolean visible
    ) {
    }

    @Schema(description = "공통 코드 (숨긴 것 포함, 트리 구조)")
    public record CodeResponse(
            @Schema(description = "코드 ID", example = "REGION_SEOUL")
            String codeId,
            @Schema(description = "그룹", example = "REGION")
            String groupCode,
            @Schema(description = "상위 코드 ID. 최상위 코드면 null", example = "REGION_KOREA")
            String parentCodeId,
            @Schema(description = "한국어 이름", example = "서울")
            String name,
            @Schema(description = "영어 이름", example = "Seoul")
            String nameEn,
            @Schema(description = "일본어 이름", example = "ソウル")
            String nameJa,
            @Schema(description = "중국어 이름", example = "首尔")
            String nameZh,
            @Schema(description = "순서", example = "1")
            Integer sortOrder,
            @Schema(description = "표시 여부. 상위 코드를 숨기면 이 값이 true 여도 화면에 나가지 않는다", example = "true")
            boolean visible,
            @Schema(description = "하위 코드 목록")
            List<CodeResponse> children
    ) {
        public static CodeResponse of(CommonCodeEntity code, List<CodeResponse> children) {
            return new CodeResponse(code.getCodeId(), code.getGroupCode(), code.getParent() == null ? null : code.getParent().getCodeId(),
                    code.getCodeName(), code.getCodeNameEn(), code.getCodeNameJa(), code.getCodeNameZh(),
                    code.getSortOrder(), code.isVisible(), children);
        }

        /** 하위 코드까지 담는다. 트랜잭션 안에서 부른다 */
        public static CodeResponse from(CommonCodeEntity code) {
            return of(code, code.getChildren().stream().map(CodeResponse::from).toList());
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
