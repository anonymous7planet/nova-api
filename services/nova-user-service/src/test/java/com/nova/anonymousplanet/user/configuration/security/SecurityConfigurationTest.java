package com.nova.anonymousplanet.user.configuration.security;

import com.nova.anonymousplanet.security.configuration.NovaSecurityConfigurer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * user-service SecurityConfiguration 테스트
 * 공통 설정(applyCommonConfig)에 서비스 FREE_PATHS를 넘기고, 그 결과를 그대로 build 하는지 확인한다.
 * (공통 설정에서 anyRequest()가 이미 등록되므로 이후에 requestMatchers를 추가로 호출하면 안 된다.)
 */
class SecurityConfigurationTest {

    @Test
    @DisplayName("공통 설정에 서비스 FREE_PATHS를 넘기고 결과를 그대로 build 한다")
    void delegatesToCommonConfigWithServiceFreePaths() throws Exception {
        NovaSecurityConfigurer configurer = mock(NovaSecurityConfigurer.class);
        HttpSecurity http = mock(HttpSecurity.class);
        DefaultSecurityFilterChain chain = mock(DefaultSecurityFilterChain.class);
        when(configurer.applyCommonConfig(same(http), any(String[].class))).thenReturn(http);
        when(http.build()).thenReturn(chain);

        SecurityFilterChain result = new SecurityConfiguration(configurer).securityFilterChain(http);

        assertSame(chain, result);
        verify(configurer).applyCommonConfig(same(http), any(String[].class));
        verify(http).build();
        // build 외에 authorizeHttpRequests 등 추가 설정을 호출하지 않는다.
        verifyNoMoreInteractions(http);
    }
}
