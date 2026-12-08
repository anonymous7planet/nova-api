package com.nova.anonymousplanet.core.configuration.feign;

import com.nova.anonymousplanet.core.constant.DisplayTypeCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
import feign.Request;
import feign.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * NovaErrorDecoder: 원격 서비스 에러 응답을 Nova 예외로 변환하는 동작 검사
 */
class NovaErrorDecoderTest {

    private static final String METHOD_KEY = "UserClient#getUser(Long)";

    private final NovaErrorDecoder decoder = new NovaErrorDecoder();

    @Test
    @DisplayName("Nova 표준 에러 응답은 상태·코드·메시지를 그대로 전달하는 RemoteServiceException이 된다")
    void standardBodyIsPassedThrough() {
        String body = """
                {"success":false,"data":null,
                 "error":{"code":"AUTH-404-01","message":"회원 정보를 찾을 수 없습니다.","displayType":"TOAST"}}
                """;

        Exception decoded = decoder.decode(METHOD_KEY, response(404, body));

        RemoteServiceException ex = assertInstanceOf(RemoteServiceException.class, decoded);
        assertEquals(HttpStatus.NOT_FOUND, ex.getErrorCode().getStatus());
        assertEquals("AUTH-404-01", ex.getErrorCode().getCode());
        assertEquals("회원 정보를 찾을 수 없습니다.", ex.getUserMessage());
        assertEquals(DisplayTypeCode.TOAST, ex.getDisplayType());
        assertEquals(METHOD_KEY, ex.getLogContext().get("feignMethod"));
    }

    @Test
    @DisplayName("알 수 없는 displayType은 ALERT로 처리한다")
    void unknownDisplayTypeFallsBackToAlert() {
        String body = "{\"error\":{\"code\":\"SYSTEM-500-01\",\"message\":\"오류\",\"displayType\":\"???\"}}";

        NovaApplicationException ex = (NovaApplicationException) decoder.decode(METHOD_KEY, response(500, body));

        assertEquals(DisplayTypeCode.ALERT, ex.getDisplayType());
    }

    @Test
    @DisplayName("Nova 표준이 아닌 응답(HTML 등)은 502 ServerException이 된다")
    void nonStandardBodyBecomesBadGateway() {
        Exception decoded = decoder.decode(METHOD_KEY, response(503, "<html>Service Unavailable</html>"));

        ServerException ex = assertInstanceOf(ServerException.class, decoded);
        assertEquals(CommonErrorCode.BAD_GATEWAY, ex.getErrorCode());
        assertEquals(503, ex.getLogContext().get("status"));
        assertEquals(METHOD_KEY, ex.getLogContext().get("feignMethod"));
    }

    @Test
    @DisplayName("본문이 없으면 502 ServerException이 된다")
    void emptyBodyBecomesBadGateway() {
        Exception decoded = decoder.decode(METHOD_KEY, response(500, null));

        ServerException ex = assertInstanceOf(ServerException.class, decoded);
        assertEquals(CommonErrorCode.BAD_GATEWAY, ex.getErrorCode());
    }

    private Response response(int status, String body) {
        Request request = Request.create(Request.HttpMethod.GET, "http://user-service/api/v1/users/1",
                Map.of(), null, StandardCharsets.UTF_8, null);
        Response.Builder builder = Response.builder()
                .status(status)
                .reason("test")
                .request(request)
                .headers(Map.of());
        if (body != null) {
            builder.body(body, StandardCharsets.UTF_8);
        }
        return builder.build();
    }
}
