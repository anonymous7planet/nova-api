package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : SignupApprovalInterceptor
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 승인 대기 회원이 다른 회원과 만나는 기능을 쓰지 못하게 막는다 (403 AUTH-403-08)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public class SignupApprovalInterceptor implements HandlerInterceptor {

    /** 막을 주소. 다른 회원을 보거나 연락하는 API를 새로 만들면 여기에도 넣는다 */
    static final String[] PATHS = {"/v1/recommendations/**", "/v1/friend-requests/**", "/v1/friends/**", "/v1/chat-rooms/**", "/v1/blocks/**", "/v1/reports/**"};

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserInfo user = UserContext.getUserInfo();
        if (user != null && user.userStatus() == UserStatusCode.PENDING) {
            throw new ForbiddenException(AuthErrorCode.SIGNUP_APPROVAL_REQUIRED);
        }
        return true;
    }
}
