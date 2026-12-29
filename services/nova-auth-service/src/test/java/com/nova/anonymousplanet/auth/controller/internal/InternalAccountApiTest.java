package com.nova.anonymousplanet.auth.controller.internal;

import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.handler.RestExceptionHandler;
import com.nova.anonymousplanet.auth.service.InternalAccountService;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.configuration.NovaFeignAutoConfiguration;
import com.nova.anonymousplanet.core.configuration.NovaJacksonAutoConfiguration;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.exception.common.RemoteServiceException;
import com.nova.anonymousplanet.security.configuration.NovaSecurityAutoConfiguration;
import com.nova.anonymousplanet.security.configuration.XssAutoConfiguration;
import com.nova.anonymousplanet.security.configuration.XssWebMvcAutoConfiguration;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.feign.NovaFeignInterceptor;
import feign.RetryableException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.internal
 * fileName : InternalAccountApiTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 내부 계정 API 를 실제 HTTP 로 확인한다. auth 의 컨트롤러를 켜고, 다른 서비스가 쓰는 AccountInternalClient(Feign)로 부른다.
 * 부르는 쪽과 받는 쪽의 주소·값이 어긋나면 실패한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class InternalAccountApiTest {

    private static final String SECRET = "test-gateway-secret";
    private static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 28, 10, 0);

    private final MemberAccountService accounts = mock(MemberAccountService.class);
    private final InternalAccountService internal = mock(InternalAccountService.class);
    private ConfigurableApplicationContext auth;

    @BeforeEach
    void startAuth() {
        auth = new SpringApplicationBuilder(AuthApp.class).web(WebApplicationType.SERVLET)
                .initializers(context -> {
                    context.getBeanFactory().registerSingleton("memberAccountService", accounts);
                    context.getBeanFactory().registerSingleton("internalAccountService", internal);
                })
                .run("--server.port=0", "--server.address=127.0.0.1", "--spring.application.name=nova-auth-service",
                        "--spring.config.location=optional:classpath:/none/", "--spring.main.banner-mode=off", "--spring.cloud.config.enabled=false",
                        "--nova.security.x-gateway-secret=" + SECRET);
    }

    @AfterEach
    void stop() {
        UserContext.clear();
        auth.close();
    }

    @Test
    @DisplayName("조회: 모든 값이 그대로 전달된다. 이름의 특수문자도 바뀌지 않는다")
    void reads() {
        var agreements = new AccountDto.AgreementsResponse(YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        var account = new AccountDto.AccountResponse("member", "a&b@example.com", "O'Brien <\"&\">", "01012345678", "서울", "강남구", LoginProviderCode.LOCAL, agreements);
        when(accounts.getAccount(1L)).thenReturn(account);
        when(accounts.getDetail(1L)).thenReturn(new MemberAccountDto.Detail(account, "욕설 & 비방", TIME, null, null));
        when(accounts.lockForProfile(1L)).thenReturn(new MemberAccountDto.Created(1L, "member", UserStatusCode.PENDING, TIME, null, "enc+/=", "hash", "enc2", GenderCode.MALE, LocalDate.of(1995, 3, 1)));
        when(accounts.lock(1L)).thenReturn(new MemberAccountDto.State(1L, "member", UserRoleCode.USER, UserStatusCode.SUSPENDED, TIME, TIME.plusDays(15), null, null));
        when(accounts.lockByUuid("member")).thenReturn(java.util.Optional.of(new MemberAccountDto.State(1L, "member", UserRoleCode.USER, UserStatusCode.NORMAL, null, null, null, null)));
        when(accounts.getLoginIds(List.of(8L, 9L))).thenReturn(Map.of(9L, "manager01"));
        when(accounts.getMaskedNames(List.of(1L))).thenReturn(Map.of(1L, "홍*동"));
        when(accounts.findMemberIdsByContact("a&b@example.com")).thenReturn(List.of(1L));
        when(accounts.findPurgeTargets(0L, TIME, List.of(3L), 100)).thenReturn(List.of(1L, 2L));

        var expected = new AccountInternalDto.Account("member", "a&b@example.com", "O'Brien <\"&\">", "01012345678", "서울", "강남구",
                LoginProviderCode.LOCAL, YesNoCode.YES, YesNoCode.YES, YesNoCode.NO, YesNoCode.NO);
        call("nova-member-service", client -> {
            UserContext.setUserInfo(new UserInfo(1L, "member", UserRoleCode.USER, UserStatusCode.NORMAL, "127.0.0.1"));
            assertThat(client.getMyAccount()).isEqualTo(expected);
            assertThat(client.getDetail(1L)).isEqualTo(new AccountInternalDto.Detail(expected, "욕설 & 비방", TIME, null, null));
            assertThat(client.getProfileSource(1L)).isEqualTo(new AccountInternalDto.ProfileSource(1L, "member", UserStatusCode.PENDING, TIME, null, "enc+/=", "hash", "enc2", GenderCode.MALE, LocalDate.of(1995, 3, 1)));
            assertThat(client.getState(1L)).isEqualTo(new AccountInternalDto.State(1L, "member", UserRoleCode.USER, UserStatusCode.SUSPENDED, TIME, TIME.plusDays(15), null, null));
            assertThat(client.getStateByUuid("member").userId()).isEqualTo(1L);
            assertThatThrownBy(() -> client.getStateByUuid("nobody")).isInstanceOfSatisfying(RemoteServiceException.class,
                    e -> assertThat(e.getErrorCode().getStatus().value()).isEqualTo(404));
            assertThat(client.getLoginIds(List.of(8L, 9L)).names()).isEqualTo(Map.of(9L, "manager01"));
            assertThat(client.getMaskedNames(List.of(1L)).names()).isEqualTo(Map.of(1L, "홍*동"));
            assertThat(client.findByContact(new AccountInternalDto.ContactRequest("a&b@example.com")).userIds()).containsExactly(1L);
            assertThat(client.findPurgeTargets(new AccountInternalDto.PurgeTargetRequest(0L, TIME, List.of(3L), 100)).userIds()).containsExactly(1L, 2L);
        });
    }

    @Test
    @DisplayName("변경: 정지·해제·승인·신고 횟수·사는 곳·개인정보 삭제")
    void writes() {
        call("nova-member-service", client -> {
            client.suspend(1L, new AccountInternalDto.SuspendRequest("욕설", TIME, null));
            client.resume(1L);
            client.approve(1L);
            client.increaseReportCount(1L);
            client.purge(1L, new AccountInternalDto.PurgeRequest(TIME, true));
            UserContext.setUserInfo(new UserInfo(1L, "member", UserRoleCode.USER, UserStatusCode.NORMAL, "127.0.0.1"));
            client.changeMyAddress(new AccountInternalDto.AddressRequest("부산", "해운대구"));
        });
        verify(internal).suspend(1L, "욕설", TIME, null);
        verify(internal).resume(1L);
        verify(internal).approve(1L);
        verify(internal).increaseReportCount(1L);
        verify(internal).purge(1L, TIME, true, TIME);
        verify(accounts).changeAddress(1L, "부산", "해운대구");
    }

    @Test
    @DisplayName("게이트웨이를 거친 요청은 403 이고 아무것도 바꾸지 않는다")
    void gatewayIsRejected() {
        call("nova-gateway-server", client -> assertThatThrownBy(() -> client.suspend(1L, new AccountInternalDto.SuspendRequest("욕설", TIME, null)))
                .isInstanceOfSatisfying(RemoteServiceException.class, e -> assertThat(e.getErrorCode().getStatus().value()).isEqualTo(403)));
        verifyNoInteractions(internal);
    }

    @Test
    @DisplayName("로그인 정보 없이 본인 정보를 부르면 401")
    void anonymous() {
        call("nova-member-service", client -> assertThatThrownBy(client::getMyAccount)
                .isInstanceOfSatisfying(RemoteServiceException.class, e -> assertThat(e.getErrorCode().getStatus().value()).isEqualTo(401)));
        verifyNoInteractions(accounts);
    }

    @Test
    @DisplayName("auth 가 처리에 실패하거나 꺼져 있으면 부른 쪽에도 예외가 난다")
    void failure() {
        doThrow(new IllegalStateException("Redis 꺼짐")).when(internal).suspend(1L, "욕설", TIME, null);
        var request = new AccountInternalDto.SuspendRequest("욕설", TIME, null);
        call("nova-member-service", client -> {
            assertThatThrownBy(() -> client.suspend(1L, request))
                    .isInstanceOfSatisfying(RemoteServiceException.class, e -> assertThat(e.getErrorCode().getStatus().value()).isEqualTo(500));
            auth.close();
            assertThatThrownBy(() -> client.suspend(1L, request)).isInstanceOf(RetryableException.class);
        });
    }

    private void call(String caller, Consumer<AccountInternalClient> test) {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, NovaJacksonAutoConfiguration.class,
                        HttpMessageConvertersAutoConfiguration.class, FeignAutoConfiguration.class, NovaFeignAutoConfiguration.class))
                .withUserConfiguration(CallerApp.class)
                .withBean(NovaFeignInterceptor.class, () -> new NovaFeignInterceptor(SECRET, caller))
                .withPropertyValues("spring.cloud.openfeign.client.config.accountInternalClient.url=http://127.0.0.1:"
                        + auth.getEnvironment().getProperty("local.server.port"))
                .run(context -> test.accept(context.getBean(AccountInternalClient.class)));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(clients = AccountInternalClient.class)
    static class CallerApp {
    }

    @Configuration(proxyBeanMethods = false)
    @ImportAutoConfiguration({PropertyPlaceholderAutoConfiguration.class, TomcatServletWebServerAutoConfiguration.class, DispatcherServletAutoConfiguration.class, WebMvcAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class, JacksonAutoConfiguration.class, NovaJacksonAutoConfiguration.class,
            XssAutoConfiguration.class, XssWebMvcAutoConfiguration.class, NovaSecurityAutoConfiguration.class})
    @Import({InternalAccountController.class, com.nova.anonymousplanet.auth.service.LocalAccountInternalClient.class, RestExceptionHandler.class})
    static class AuthApp {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-28T01:00:00Z"), ZoneId.of("Asia/Seoul"));
        }

        @Bean
        DiscoveryClient discoveryClient() {
            return mock(DiscoveryClient.class);
        }
    }
}
