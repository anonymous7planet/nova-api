package com.nova.anonymousplanet.web.configuration.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration.properties
 * fileName : SwaggerProperties
 * author : Jinhong Min
 * date : 2026-03-04
 * description :
 * Swagger 설정 (nova.swagger.*)
 * - headerValue: Swagger 문서 키. 기본값 없음 (공개 저장소에 적힌 기본값은 누구나 알 수 있다). Swagger 를 켰는데 없으면 시작 실패
 * - gatewayHeader·gatewaySecret: 지금은 쓰지 않음 (게이트웨이 시크릿은 브라우저에 입력하지 않는다). 호환을 위해 남겨 둔다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-04      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      키 기본값(nova-default-secret 등) 제거
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.swagger")
public record SwaggerProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("X-Nova-Swagger-Key") String headerName,
        String headerValue,                     // 기본값 없음
        @DefaultValue("X-Gateway-Secret") String gatewayHeader,   // 지금은 쓰지 않음
        String gatewaySecret                    // 지금은 쓰지 않음, 기본값 없음
) {}