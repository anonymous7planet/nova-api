package com.nova.anonymousplanet.member.activity;

import com.nova.anonymousplanet.security.activity.AdminActivityRecorder;
import com.nova.anonymousplanet.member.handler.RestExceptionHandler;
import com.nova.anonymousplanet.member.controller.v1.AdminMemberController;
import com.nova.anonymousplanet.member.service.AdminMemberService;
import com.nova.anonymousplanet.member.service.UserSanctionService;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.activity.AdminActivityRecord;
import com.nova.anonymousplanet.security.configuration.NovaAdminActivityAutoConfiguration;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.interceptor.NovaAdminAccessInterceptor;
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
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.activity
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

    private final AdminActivityRecorder activityService = mock(AdminActivityRecorder.class);
    private final AdminMemberService memberService = mock(AdminMemberService.class);
    private final UserSanctionService sanctionService = mock(UserSanctionService.class);
    private final AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
    private MockMvc mockMvc;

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
            beans.registerSingleton("memberService", memberService);
            beans.registerSingleton("sanctionService", sanctionService);
            beans.registerSingleton("memberActivityService", mock(com.nova.anonymousplanet.member.service.AdminMemberActivityService.class));
        });
        context.register(Web.class, RestExceptionHandler.class,
                AdminMemberController.class, NovaAdminActivityAutoConfiguration.class);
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
        }).when(memberService).suspend(any(), any(), any());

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

}
