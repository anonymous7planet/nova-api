package com.nova.anonymousplanet.core.dto;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.dto
 * fileName : InternalPayload
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 서비스끼리만 주고받는 응답 표시. 화면에 바로 내보내지 않으므로 HTML 특수문자를 바꾸지 않고 원래 값으로 보낸다 (XssWebMvcAutoConfiguration)
 * 바꿔서 보내면 받은 서비스가 화면에 내보낼 때 한 번 더 바뀐다. 응답의 가장 바깥 타입에 붙인다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
public interface InternalPayload {
}
