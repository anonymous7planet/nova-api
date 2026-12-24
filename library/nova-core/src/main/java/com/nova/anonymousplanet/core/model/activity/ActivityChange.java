package com.nova.anonymousplanet.core.model.activity;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.model.activity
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
public record ActivityChange(
        String field,   // 바뀐 항목 (예: 상태)
        String before,  // 바꾸기 전 (새로 만든 것이면 null)
        String after    // 바꾼 후
) {
}
