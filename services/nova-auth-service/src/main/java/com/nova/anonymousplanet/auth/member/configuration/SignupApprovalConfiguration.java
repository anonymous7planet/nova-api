package com.nova.anonymousplanet.auth.member.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : SignupApprovalConfiguration
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 승인 대기 회원을 막는 인터셉터 등록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
public class SignupApprovalConfiguration implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SignupApprovalInterceptor()).addPathPatterns(SignupApprovalInterceptor.PATHS);
    }
}
