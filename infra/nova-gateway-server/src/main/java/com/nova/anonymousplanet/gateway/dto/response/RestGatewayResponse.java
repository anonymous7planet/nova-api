package com.nova.anonymousplanet.gateway.dto.response;

import lombok.Builder;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.dto.response
 * fileName : RestGatewayResponse
 * author : Jinhong Min
 * date : 2025-11-14
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-14      Jinhong Min      최초 생성
 * ==============================================
 */
@Deprecated
public record RestGatewayResponse(
        boolean isSuccess,
        String message,
        String traceId,
        String spanId,
        String path,
        GatewayErrorSet error,
        LocalDateTime timestamp
) implements Serializable {

    @Builder
    public RestGatewayResponse {
        timestamp = LocalDateTime.now();
    }

    public static RestGatewayResponse error(String path, String traceId, GatewayErrorSet error) {
        return RestGatewayResponse.builder()
                .isSuccess(false)
                .message("실패")
                .path(path)
                .traceId(traceId)
                .spanId(traceId) // Gateway에서는 traceId와 spanId 값이 같다
                .error(error)
                .build();
    }

    public record GatewayErrorSet(
            String code,
            String titleMessage,
            String detailMessage
    ) {}
}