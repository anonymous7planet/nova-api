package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : ProfileRequiredInterceptor
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 가입만 하고 프로필을 저장하지 않은 회원을 막는다 (403 AUTH-403-11). 앱은 이 코드를 받으면 프로필 입력 화면을 연다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@RequiredArgsConstructor
public class ProfileRequiredInterceptor implements HandlerInterceptor {

    /** 막을 주소. 프로필이 있어야 하는 API를 새로 만들면 여기에도 넣는다. 비밀번호 변경·탈퇴·약관·알림함은 프로필 없이도 쓴다 */
    static final String[] PATHS = {"/v1/members/me", "/v1/members/me/profile", "/v1/members/me/modes/**", "/v1/members/me/service-mode",
            "/v1/members/me/preference", "/v1/members/me/approval", "/v1/members/*/profile-images/**", "/v1/recommendations/**",
            "/v1/friend-requests/**", "/v1/friends/**", "/v1/chat-rooms/**", "/v1/blocks/**", "/v1/reports/**", "/v1/surveys/**", "/v1/inquiries/**"};

    private final UserProfileRepository userProfileRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserInfo user = UserContext.getUserInfo();
        if (user == null || user.userId() == null || user.userRole() != UserRoleCode.USER || isProfileCreation(request)) {
            return true;
        }
        if (!userProfileRepository.existsById(user.userId())) {
            throw new ForbiddenException(AuthErrorCode.PROFILE_REQUIRED);
        }
        return true;
    }

    /** 프로필 만들기는 프로필이 없을 때 부르는 API다 */
    private static boolean isProfileCreation(HttpServletRequest request) {
        return "POST".equals(request.getMethod()) && request.getRequestURI().endsWith("/v1/members/me/profile");
    }
}
