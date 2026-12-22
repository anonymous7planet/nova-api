package com.nova.anonymousplanet.core.model.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.model.request
 * fileName : NovaRequest
 * author : Jinhong Min
 * date : 2026-02-28
 * description :
 * 요청 본문 감싸기 { header, body }
 * - body: 실제 데이터 (필수)
 * - header: 선택. 서버는 읽지 않는다. 기기 정보는 HTTP 헤더(X-Device-Id, X-Device-Type, X-App-Version)로 보낸다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-28      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      header 선택 항목으로 변경 (기기 정보는 HTTP 헤더로 통일)
 * 2026-12-22      Jinhong Min      검증 문구를 메시지 키({violation.*})로 변경 (4개 언어)
 * ==============================================
 */
public record NovaRequest<T>(
        RequestHeader header,

        @Valid
        @NotNull(message = "{violation.body.required}")
        T body
) {
    /**
     * 공통 요청 메타데이터 (선택, 예전 형식 호환용). 서버는 이 값을 읽지 않는다.
     */
    public record RequestHeader(
            String deviceType,   // IOS, ANDROID, WEB 등 → X-Device-Type 헤더 사용
            String deviceId,     // 기기 고유 ID → X-Device-Id 헤더 사용
            String appVersion,   // 앱 버전 → X-App-Version 헤더 사용

            LocalDateTime requestTime // 요청 생성 시각
    ) {
        // Compact Constructor: 기본값 설정
        public RequestHeader {
            if (requestTime == null) {
                requestTime = LocalDateTime.now();
            }
        }
    }
}
