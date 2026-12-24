package com.nova.anonymousplanet.auth.activity;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : ActivityChange
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 바꾸기 전/후 값 하나. 비밀번호·연락처 같은 값은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Schema(description = "바꾸기 전/후 값")
public record ActivityChange(
        @Schema(description = "바뀐 항목", example = "상태")
        String field,
        @Schema(description = "바꾸기 전 (새로 만든 것이면 null)", example = "정상 이용 중")
        String before,
        @Schema(description = "바꾼 후", example = "이용 정지")
        String after
) {
}
