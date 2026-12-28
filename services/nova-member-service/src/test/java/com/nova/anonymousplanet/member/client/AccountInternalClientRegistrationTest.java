package com.nova.anonymousplanet.member.client;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.configuration.NovaFeignAutoConfiguration;
import com.nova.anonymousplanet.member.MemberServiceApplication;
import feign.RetryableException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.client
 * fileName : AccountInternalClientRegistrationTest
 * author : Jinhong Min
 * date : 2026-12-28
 * description : 회원 서비스가 auth 내부 API 를 부를 수 있게 등록됐는지, auth 가 꺼져 있으면 실패하는지
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
class AccountInternalClientRegistrationTest {

    @Test
    @DisplayName("회원 서비스 설정에 auth 내부 API 호출이 들어 있다")
    void registered() {
        assertThat(MemberServiceApplication.class.getAnnotation(EnableFeignClients.class).basePackageClasses())
                .contains(MemberServiceApplication.class, AccountInternalClient.class);
    }

    @Test
    @DisplayName("auth 가 꺼져 있으면 정지 요청은 조용히 넘어가지 않고 예외가 난다")
    void authDown() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class,
                        FeignAutoConfiguration.class, NovaFeignAutoConfiguration.class))
                .withUserConfiguration(CallerApp.class)
                .withPropertyValues("spring.cloud.openfeign.client.config.accountInternalClient.url=http://127.0.0.1:1") // 아무도 듣지 않는 포트
                .run(context -> assertThatThrownBy(() -> context.getBean(AccountInternalClient.class)
                        .suspend(1L, new AccountInternalDto.SuspendRequest("욕설", LocalDateTime.of(2026, 12, 28, 10, 0), null)))
                        .isInstanceOf(RetryableException.class));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableFeignClients(basePackageClasses = AccountInternalClient.class)
    static class CallerApp {
    }
}
