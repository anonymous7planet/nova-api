package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.system.entity.CommonCodeEntity;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : CommonCodeResponse
 * author : Jinhong Min
 * date : 2026-01-09
 * description : 공통 코드 반환
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-09      Jinhong Min      최초 생성
 * ==============================================
 */
@Schema(description = "DB 공통 코드 (트리 구조)")
public record CommonCodeResponse(
        @Schema(description = "코드 ID", example = "HOBBY_01")
        String codeId,
        @Schema(description = "요청 언어로 된 코드 이름", example = "등산")
        String codeName,
        @Schema(description = "하위 코드 목록 (사용·표시 중인 것만)")
        List<CommonCodeResponse> children
) {
    /**
     * 언어 설정을 반영하여 엔티티를 DTO로 변환
     */
    public static CommonCodeResponse from(CommonCodeEntity entity, String lang) {
        return new CommonCodeResponse(
                entity.getCodeId(),
                entity.getLocaleName(lang),
                entity.getChildren().stream()
                        .filter(c -> "Y".equals(c.getIsUsed()) && "Y".equals(c.getIsDisplay()))
                        .map(c -> from(c, lang))
                        .toList()
        );
    }
}
