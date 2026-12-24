package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.core.util.RegexUtils;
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
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : AdminActivityBodyAdvice
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 요청·응답 본문에서 활동 기록에 넣을 값(아이디, 대상, 사유, 오류 코드)만 골라 담는다. 비밀번호·토큰·연락처는 담지 않는다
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
        Object content = body instanceof NovaRequest<?> request ? request.body() : null;
        if (content instanceof ActivityReason reason) {
            AdminActivityContext.put(AdminActivityContext.Key.REASON, reason.reason());
        }
        switch (content) {
            case UserAuthDto.AdminLoginRequest login -> putId(AdminActivityContext.Key.LOGIN_ID, login.loginId());
            case UserAuthDto.AdminPasswordChangeRequest change -> putId(AdminActivityContext.Key.LOGIN_ID, change.loginId());
            case AdminAccountDto.CreateRequest create -> putId(AdminActivityContext.Key.TARGET, create.loginId());
            case null, default -> { }
        }
        return body;
    }

    /** 아이디 모양일 때만 담는다. 아이디 칸에 비밀번호를 잘못 넣은 값이 기록에 남지 않게 한다 */
    private static void putId(AdminActivityContext.Key key, String loginId) {
        if (loginId != null && RegexUtils.isAdminId(loginId)) {
            AdminActivityContext.put(key, loginId.toLowerCase(Locale.ROOT));
        }
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof NovaResponse<?> answer) {
            if (answer.error() != null) {
                AdminActivityContext.put(AdminActivityContext.Key.ERROR_CODE, answer.error().code());
            }
            if (answer.data() instanceof AdminAccountDto.CreateResponse created) {
                AdminActivityContext.put(AdminActivityContext.Key.TARGET, created.loginId()); // 서버가 만든 아이디
            }
        }
        return body;
    }
}
