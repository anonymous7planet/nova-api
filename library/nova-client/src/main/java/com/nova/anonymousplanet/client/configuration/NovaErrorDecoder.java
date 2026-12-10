package com.nova.anonymousplanet.client.configuration;

import com.fasterxml.jackson.databind.JsonNode;
import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.RemoteErrorCode;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
import com.nova.anonymousplanet.core.util.JsonUtils;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.configuration
 * fileName : NovaErrorDecoder
 * author : Jinhong Min
 * date : 2026-03-15
 * description :
 * Feign 호출 실패 응답을 Nova 예외로 변환
 * - Nova 표준 에러 응답(NovaResponse.error)이면 RemoteServiceException으로 상태/코드/메시지를 그대로 전달
 * - 그 외(본문 없음, 파싱 실패 등)는 ServerException(COMMON-502-00)으로 변환
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-03-15      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      존재하지 않는 error.status 참조로 항상 RuntimeException이 반환되던 문제 수정, 빈 등록
 * 2026-12-10      Jinhong Min      @Component 제거, NovaFeignAutoConfiguration에서 빈으로 등록
 * ==============================================
 */
@Slf4j
public class NovaErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methodKey, Response response) {
        HttpStatus status = HttpStatus.resolve(response.status());
        String body = readBody(response);

        try {
            JsonNode errorNode = (body == null || body.isBlank()) ? null : JsonUtils.getMapper().readTree(body).get("error");
            if (errorNode != null && errorNode.hasNonNull("code")) {
                RemoteErrorCode remote = new RemoteErrorCode(
                        status != null ? status : HttpStatus.BAD_GATEWAY,
                        errorNode.get("code").asText(),
                        errorNode.path("message").asText(CommonErrorCode.BAD_GATEWAY.getMessage()),
                        resolveDisplayType(errorNode.path("displayType").asText(null))
                );
                return new RemoteServiceException(remote, methodKey);
            }
        } catch (Exception e) {
            log.warn("[Feign] 에러 응답 파싱 실패 method={} status={} reason={}", methodKey, response.status(), e.getMessage());
        }

        // Nova 표준 응답이 아닌 경우: 원격 서비스 응답 오류(502)로 처리
        return new ServerException(CommonErrorCode.BAD_GATEWAY)
                .logContext("reason", "Feign 비표준 에러 응답")
                .logContext("feignMethod", methodKey)
                .logContext("status", response.status());
    }

    private String readBody(Response response) {
        if (response.body() == null) {
            return null;
        }
        try (InputStream inputStream = response.body().asInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private DisplayTypeCode resolveDisplayType(String code) {
        return Arrays.stream(DisplayTypeCode.values())
                .filter(type -> type.getCode().equals(code))
                .findFirst()
                .orElse(DisplayTypeCode.ALERT);
    }
}
