package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.server.PathContainer;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.util.pattern.PathPatternParser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : ProfileRequiredInterceptorTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 프로필이 없는 회원을 막는 조건과 주소 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
class ProfileRequiredInterceptorTest {

    private final UserProfileRepository profiles = mock(UserProfileRepository.class);
    private final ProfileRequiredInterceptor interceptor = new ProfileRequiredInterceptor(profiles);

    @AfterEach
    void logout() {
        UserContext.clear();
    }

    private boolean call(UserRoleCode role, String method, String path) {
        UserContext.setUserInfo(new UserInfo(7L, "uuid-7", role, null, "127.0.0.1"));
        return interceptor.preHandle(new MockHttpServletRequest(method, path), new MockHttpServletResponse(), new Object());
    }

    @Test
    @DisplayName("회원에게 프로필이 없으면 403(AUTH-403-11), 있으면 통과")
    void requiresProfile() {
        assertThatThrownBy(() -> call(UserRoleCode.USER, "GET", "/v1/friends")).isInstanceOfSatisfying(ForbiddenException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.PROFILE_REQUIRED));
        assertThatThrownBy(() -> call(UserRoleCode.USER, "PUT", "/v1/members/me/profile")).isInstanceOf(ForbiddenException.class);

        when(profiles.existsById(7L)).thenReturn(true);
        assertThat(call(UserRoleCode.USER, "GET", "/v1/friends")).isTrue();
    }

    @Test
    @DisplayName("프로필 만들기와 관리자 요청, 로그인하지 않은 요청은 프로필을 확인하지 않는다")
    void skips() {
        assertThat(call(UserRoleCode.USER, "POST", "/v1/members/me/profile")).isTrue();
        assertThat(call(UserRoleCode.MANAGER, "GET", "/v1/friends")).isTrue();
        UserContext.clear();
        assertThat(interceptor.preHandle(new MockHttpServletRequest("GET", "/v1/friends"), new MockHttpServletResponse(), new Object())).isTrue();
        verifyNoInteractions(profiles);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"/v1/members/me, true", "/v1/members/me/profile-images, true", "/v1/members/some-uuid/profile-images/a.jpg, true", "/v1/members/me/modes/FRIEND, true",
            "/v1/surveys/today, true", "/v1/chat-rooms/3/messages, true", "/v1/inquiries, true",
            "/v1/members/me/withdraw, false", "/v1/members/me/password, false", "/v1/members/me/agreements, false", "/v1/members/me/sanctions, false", "/v1/notifications, false"})
    @DisplayName("프로필이 필요한 주소만 막고, 탈퇴·비밀번호·약관·알림함은 막지 않는다")
    void paths(String path, boolean blocked) {
        boolean matched = Arrays.stream(ProfileRequiredInterceptor.PATHS)
                .anyMatch(pattern -> PathPatternParser.defaultInstance.parse(pattern).matches(PathContainer.parsePath(path)));
        assertThat(matched).isEqualTo(blocked);
    }
}
