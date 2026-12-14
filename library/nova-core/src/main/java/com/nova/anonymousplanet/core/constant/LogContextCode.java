package com.nova.anonymousplanet.core.constant;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant
 * fileName : RequestHeaderCode
 * author : Jinhong Min
 * date : 2026-01-22
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-22      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      X-Device-Id 추가 (기기 정보는 헤더로 통일)
 * ==============================================
 */

@Getter
@RequiredArgsConstructor
public enum LogContextCode {
    TRACE_ID("X-Trace-Id", "traceId", true),
    SPAN_ID("X-Span-Id", "spanId", true),           // 서비스(구간)별 요청 ID

    USER_ID("X-User-Id", "userId", true),
    USER_UUID("X-User-Uuid", "userUuid", true),
    USER_ROLE("X-User-Role", "userRole", true),
    USER_STATUS("X-User-Status", "userStatus", false),

    CLIENT_IP("X-Client-IP", "clientIp", true),
    USER_AGENT("User-Agent", "userAgent", false),

    DEVICE_ID("X-Device-Id", "deviceId", true),     // 기기 고유 ID. 로그인 세션을 기기별로 구분한다
    DEVICE_TYPE("X-Device-Type", "deviceType", true),
    OS_TYPE("X-Os-Type", "osType", false),
    OS_VERSION("X-Os-Version", "osVersion", false),
    APP_VERSION("X-App-Version", "appVersion", false),

    ACCEPT_LANGUAGE("Accept-Language", "lang", true), // 요청 언어. 게이트웨이가 지원 언어(ko·en·ja·zh) 하나로 맞춰 넘긴다

    GATEWAY_SECRET("X-Gateway-Secret", null, false),
    SERVICE_NAME("X-Service-Name", null, false),

    REQUEST_PATH("X-Request-Path", "path", true),

    NOVA_SECRET("X-Nova-Secret", null, false),     // 앱 구분용 이름표 (앱 안에 들어가는 값이라 비밀이 아님, 보안 장치로 쓰지 않는다)
    ;

    private final String headerKey;
    private final String mdcKey;
    private final boolean mdcSupport;
}
