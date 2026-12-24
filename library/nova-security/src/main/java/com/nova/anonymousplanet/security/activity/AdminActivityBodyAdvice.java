package com.nova.anonymousplanet.security.activity;

import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.lang.reflect.Type;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivityBodyAdvice
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 요청의 사유와 응답의 오류 코드를 활동 기록에 담는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ControllerAdvice
public class AdminActivityBodyAdvice extends RequestBodyAdviceAdapter implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter parameter, Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        return NovaRequest.class.isAssignableFrom(parameter.getParameterType());
    }

    /** 검증 전에 불리므로 검증에 실패한 요청도 담는다 */
    @Override
    public Object afterBodyRead(Object body, HttpInputMessage input, MethodParameter parameter, Type targetType,
                                Class<? extends HttpMessageConverter<?>> converterType) {
        if (body instanceof NovaRequest<?> request && request.body() instanceof ActivityReason reason) {
            AdminActivityContext.put(AdminActivityContext.Key.REASON, reason.reason());
        }
        return body;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof NovaResponse<?> answer && answer.error() != null) {
            AdminActivityContext.put(AdminActivityContext.Key.ERROR_CODE, answer.error().code());
        }
        return body;
    }
}
