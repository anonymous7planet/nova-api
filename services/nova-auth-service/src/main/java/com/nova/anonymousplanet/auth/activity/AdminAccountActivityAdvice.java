package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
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
import java.util.function.Consumer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : AdminAccountActivityAdvice
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 로그인·추가의 본문에서 아이디만 골라 활동 기록에 담는다. 비밀번호·토큰은 담지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ControllerAdvice
public class AdminAccountActivityAdvice extends RequestBodyAdviceAdapter implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter parameter, Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        return NovaRequest.class.isAssignableFrom(parameter.getParameterType());
    }

    /** 검증 전에 불리므로 검증에 실패한 요청도 담는다 */
    @Override
    public Object afterBodyRead(Object body, HttpInputMessage input, MethodParameter parameter, Type targetType,
                                Class<? extends HttpMessageConverter<?>> converterType) {
        switch (body instanceof NovaRequest<?> request ? request.body() : null) {
            case UserAuthDto.AdminLoginRequest login -> putId(AdminActivityContext::loginId, login.loginId());
            case UserAuthDto.AdminPasswordChangeRequest change -> putId(AdminActivityContext::loginId, change.loginId());
            case AdminAccountDto.CreateRequest create -> putId(AdminActivityContext::target, create.loginId());
            case null, default -> { }
        }
        return body;
    }

    /** 아이디 모양일 때만 담는다. 아이디 칸에 비밀번호를 잘못 넣은 값이 기록에 남지 않게 한다 */
    private static void putId(Consumer<String> context, String loginId) {
        if (loginId != null && RegexUtils.isAdminId(loginId)) {
            context.accept(loginId.toLowerCase(Locale.ROOT));
        }
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof NovaResponse<?> answer && answer.data() instanceof AdminAccountDto.CreateResponse created) {
            AdminActivityContext.target(created.loginId()); // 서버가 만든 아이디
        }
        return body;
    }
}
