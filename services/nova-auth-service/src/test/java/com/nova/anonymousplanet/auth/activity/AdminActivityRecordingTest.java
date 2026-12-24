package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.auth.controller.v1.UserAuthController;
import com.nova.anonymousplanet.auth.controller.v1.admin.AdminAccountCreateController;
import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.member.controller.v1.AdminMemberController;
import com.nova.anonymousplanet.auth.member.service.AdminMemberService;
import com.nova.anonymousplanet.auth.member.service.UserSanctionService;
import com.nova.anonymousplanet.auth.service.AdminActivityService;
import com.nova.anonymousplanet.auth.service.TokenService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.auth.service.UserSuspensionService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.activity.AdminActivityRecord;
import com.nova.anonymousplanet.security.configuration.NovaAdminActivityAutoConfiguration;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.interceptor.NovaAdminAccessInterceptor;
import io.swagger.v3.oas.annotations.Hidden;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : AdminActivityRecordingTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 요청이 활동 기록으로 넘어가는지 실제 인터셉터 순서로 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminActivityRecordingTest {

    private final AdminActivityService activityService = mock(AdminActivityService.class);
    private final UserAuthService userAuthService = mock(UserAuthService.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AdminMemberService memberService = mock(AdminMemberService.class);
    private final UserSuspensionService suspensionService = mock(UserSuspensionService.class);
    private final UserSanctionService sanctionService = mock(UserSanctionService.class);
    private final AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
    private MockMvc mockMvc;

    /** 어노테이션을 빠뜨린 관리자 API */
    @Hidden
    @RestController
    static class ForgottenController {
        @GetMapping("/v1/admin/forgotten")
        public String forgotten() {
            return "ok";
        }
    }

    @EnableWebMvc
    static class Web implements WebMvcConfigurer {
        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(new NovaAdminAccessInterceptor()).addPathPatterns(NovaAdminAccessInterceptor.ADMIN_PATH_PATTERN);
        }
    }

    @BeforeEach
    void setUp() {
        context.setServletContext(new MockServletContext());
        // 자동 설정의 조건(@ConditionalOnBean)이 보도록 다른 설정보다 먼저 등록한다
        context.addBeanFactoryPostProcessor((BeanDefinitionRegistryPostProcessor) registry -> {
            ConfigurableListableBeanFactory beans = (ConfigurableListableBeanFactory) registry;
            beans.registerSingleton("activityService", activityService);
            beans.registerSingleton("userAuthService", userAuthService);
            beans.registerSingleton("tokenService", tokenService);
            beans.registerSingleton("memberService", memberService);
            beans.registerSingleton("suspensionService", suspensionService);
            beans.registerSingleton("sanctionService", sanctionService);
        });
        context.register(Web.class, AdminAccountActivityAdvice.class, RestExceptionHandler.class,
                AdminMemberController.class, UserAuthController.class, AdminAccountCreateController.class, ForgottenController.class, NovaAdminActivityAutoConfiguration.class);
        context.refresh();
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        login(UserRoleCode.ADMIN);
    }

    @AfterEach
    void close() {
        UserContext.clear();
        context.close();
    }

    private static void login(UserRoleCode role) {
        UserContext.setUserInfo(new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "10.0.0.1"));
    }

    private AdminActivityRecord recorded() {
        ArgumentCaptor<AdminActivityRecord> activity = ArgumentCaptor.forClass(AdminActivityRecord.class);
        verify(activityService).record(activity.capture());
        return activity.getValue();
    }

    private void send(String path, String body, int status) throws Exception {
        mockMvc.perform(post(path).header("X-Client-IP", "203.0.113.10").header("X-Device-Id", "pc")
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":" + body + "}")).andExpect(status().is(status));
    }

    @Test
    @DisplayName("회원 정지: 누구에게, 사유, 바꾸기 전/후 값, 게이트웨이가 알려 준 IP 를 남긴다")
    void suspend() throws Exception {
        doAnswer(i -> {
            AdminActivityContext.change("상태", "정상 이용 중", "이용 정지");
            AdminActivityContext.change("같은 값", "1", "1");
            return null;
        }).when(suspensionService).suspend(any(), any(), any());

        send("/v1/admin/members/member-uuid/suspend", "{\"reason\":\"욕설 신고\"}", 200);

        AdminActivityRecord activity = recorded();
        assertThat(activity.user().userUuid()).isEqualTo("operator");
        assertThat(activity.action()).isEqualTo("MEMBER_SUSPEND");
        assertThat(activity.actionName()).isEqualTo("회원 정지");
        assertThat(activity.target()).isEqualTo("member-uuid");
        assertThat(activity.reason()).isEqualTo("욕설 신고");
        assertThat(activity.changes()).containsExactly(new ActivityChange("상태", "정상 이용 중", "이용 정지"));
        assertThat(activity.status()).isEqualTo(200);
        assertThat(activity.errorCode()).isNull();
        assertThat(activity.ipAddress()).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("권한 검사에서 거절된 요청도 403 과 오류 코드로 남는다")
    void denied() throws Exception {
        login(UserRoleCode.USER);
        mockMvc.perform(get("/v1/admin/members/member-uuid")).andExpect(status().isForbidden());
        assertThat(recorded().status()).isEqualTo(403);
        assertThat(recorded().errorCode()).startsWith("COMMON-403");
    }

    @Test
    @DisplayName("입력값이 잘못된 요청도 400 으로 남는다")
    void invalid() throws Exception {
        send("/v1/admin/members/member-uuid/suspend", "{\"reason\":\"\"}", 400);
        assertThat(recorded().status()).isEqualTo(400);
    }

    @Test
    @DisplayName("회원 찾기에 입력한 연락처와 주소의 조회 조건은 남기지 않는다")
    void keepsPersonalDataOut() throws Exception {
        send("/v1/admin/members/search?memo=user@example.com", "{\"contact\":\"user@example.com\"}", 200);
        assertThat(recorded().toString()).contains("MEMBER_SEARCH").doesNotContain("example.com");
    }

    @Test
    @DisplayName("관리자 로그인 실패: 입력한 아이디만 남기고 비밀번호는 남기지 않는다")
    void loginFailure() throws Exception {
        UserContext.clear();
        doThrow(new com.nova.anonymousplanet.auth.exception.user.UserNotFoundException()).when(userAuthService).loginAdmin(any(), any());
        send("/v1/login/admin", "{\"loginId\":\"Planet01\",\"password\":\"Secret12!\"}", 404);
        AdminActivityRecord activity = recorded();
        assertThat(activity.loginId()).isEqualTo("planet01");
        assertThat(activity.errorCode()).isEqualTo("AUTH-404-01");
        assertThat(activity.toString()).doesNotContain("Secret12!");
    }

    @Test
    @DisplayName("아이디 칸에 비밀번호를 잘못 넣어도 그 값은 남지 않는다")
    void passwordInIdField() throws Exception {
        UserContext.clear();
        send("/v1/login/admin", "{\"loginId\":\"Secret12!\",\"password\":\"x\"}", 400);
        assertThat(recorded().toString()).doesNotContain("Secret12!");
    }

    @Test
    @DisplayName("관리자 추가: 서버가 만든 아이디를 대상으로 남기고 초기 비밀번호는 남기지 않는다")
    void create() throws Exception {
        when(userAuthService.createAdmin(any(), any()))
                .thenReturn(new AdminAccountDto.CreateResponse("new-uuid", "admin1234", "김매니저", UserRoleCode.MANAGER, "Init1234!"));
        send("/v1/admin/accounts", "{\"name\":\"김매니저\",\"role\":\"ROLE_MANAGER\"}", 200);
        assertThat(recorded().target()).isEqualTo("admin1234");
        assertThat(recorded().toString()).doesNotContain("Init1234!").doesNotContain("김매니저");
    }

    @Test
    @DisplayName("로그아웃은 토큰의 계정을 넘기고, 일반 로그인은 남기지 않는다")
    void logoutAndMemberLogin() throws Exception {
        UserContext.clear();
        send("/v1/login", "{\"email\":\"a@example.com\",\"password\":\"Secret12!\"}", 200);
        verify(activityService, never()).record(any(AdminActivityRecord.class));

        when(tokenService.logout(any())).thenReturn("owner-uuid");
        send("/v1/logout", "{\"refreshToken\":\"refresh-token\"}", 200);
        assertThat(recorded().ownerUuid()).isEqualTo("owner-uuid");
        assertThat(recorded().toString()).doesNotContain("refresh-token");
    }

    @Test
    @DisplayName("어노테이션을 빠뜨린 관리자 API 도 남고, 기록에 실패해도 응답은 그대로다")
    void forgottenAnnotationAndFailure() throws Exception {
        doThrow(new IllegalStateException("DB 끊김")).when(activityService).record(any(AdminActivityRecord.class));
        mockMvc.perform(get("/v1/admin/forgotten")).andExpect(status().isOk());
        assertThat(recorded().action()).isEqualTo("forgotten");
    }
}
