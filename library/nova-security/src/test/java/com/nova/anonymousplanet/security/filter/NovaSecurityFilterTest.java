package com.nova.anonymousplanet.security.filter;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.configuration.properties.NovaServiceSecurityProperties;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.handler.NovaAccessDeniedHandler;
import com.nova.anonymousplanet.security.matcher.ManagementPortRequestMatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.filter
 * fileName : NovaSecurityFilterTest
 * author : Jinhong Min
 * date : 2026-12-12
 * description :
 * 게이트웨이가 넘긴 사용자 헤더를 nova-core 의 UserRoleCode·UserStatusCode 로 바꿔 UserContext 에 담는지 검증
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-12      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaSecurityFilterTest {

    private static final String SECRET = "test-secret";

    private final NovaSecurityFilter filter = new NovaSecurityFilter(
            SECRET, new NovaAccessDeniedHandler(), new NovaServiceSecurityProperties(SECRET, List.of()), new ManagementPortRequestMatcher());

    @ParameterizedTest(name = "\"{0}\" → {1}")
    @CsvSource({"ROLE_ADMIN, ADMIN", "role_manager, MANAGER", "SYSTEM, SYSTEM", "user, USER"})
    @DisplayName("권한 헤더는 코드(ROLE_ADMIN)와 상수 이름(ADMIN) 모두 받는다 (대소문자 무시)")
    void toRole(String header, UserRoleCode expected) {
        assertThat(NovaSecurityFilter.toRole(header)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "\"{0}\" → USER")
    @NullAndEmptySource
    @ValueSource(strings = {"ROLE_OWNER", "???"})
    @DisplayName("권한 헤더가 없거나 모르는 값이면 가장 낮은 권한(USER)")
    void unknownRoleIsUser(String header) {
        assertThat(NovaSecurityFilter.toRole(header)).isEqualTo(UserRoleCode.USER);
    }

    @Test
    @DisplayName("상태 헤더는 코드로 바꾸고, 없거나 모르는 값이면 null")
    void toStatus() {
        assertThat(NovaSecurityFilter.toStatus("SUSPENDED")).isEqualTo(UserStatusCode.SUSPENDED);
        assertThat(NovaSecurityFilter.toStatus("normal")).isEqualTo(UserStatusCode.NORMAL);
        assertThat(NovaSecurityFilter.toStatus(null)).isNull();
        assertThat(NovaSecurityFilter.toStatus("BANNED")).isNull();
    }

    @Test
    @DisplayName("시크릿이 맞으면 사용자 헤더를 UserContext 에 담고, 요청이 끝나면 비운다")
    void setsUserContext() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/users/me");
        request.addHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), SECRET);
        request.addHeader(LogContextCode.USER_ID.getHeaderKey(), "7");
        request.addHeader(LogContextCode.USER_UUID.getHeaderKey(), "uuid-7");
        request.addHeader(LogContextCode.USER_ROLE.getHeaderKey(), "ROLE_MANAGER");
        request.addHeader(LogContextCode.USER_STATUS.getHeaderKey(), "NORMAL");

        AtomicReference<UserInfo> seen = new AtomicReference<>();
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> seen.set(UserContext.getUserInfo()));

        assertThat(seen.get().userId()).isEqualTo(7L);
        assertThat(seen.get().userRole()).isEqualTo(UserRoleCode.MANAGER);
        assertThat(seen.get().userStatus()).isEqualTo(UserStatusCode.NORMAL);
        assertThat(seen.get().isManagerOrAbove()).isTrue();
        assertThat(UserContext.getUserInfo()).isNull();
    }

    @Test
    @DisplayName("로그인 같은 공개 경로도 시크릿이 없으면 403")
    void rejectsPublicPathWithoutSecret() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/v1/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<Boolean> passed = new AtomicReference<>(false);

        filter.doFilter(request, response, (req, res) -> passed.set(true));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(passed.get()).isFalse();
    }

    @Test
    @DisplayName("헬스체크는 시크릿 없이 통과")
    void healthSkipsSecret() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/nova/management/health");
        AtomicReference<Boolean> passed = new AtomicReference<>(false);

        filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> passed.set(true));

        assertThat(passed.get()).isTrue();
    }

    @Test
    @DisplayName("시크릿이 틀리면 403 으로 막고 다음 단계로 넘기지 않는다")
    void rejectsWrongSecret() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/users/me");
        request.addHeader(LogContextCode.GATEWAY_SECRET.getHeaderKey(), "wrong");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<Boolean> passed = new AtomicReference<>(false);

        filter.doFilter(request, response, (req, res) -> passed.set(true));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(passed.get()).isFalse();
    }
}
