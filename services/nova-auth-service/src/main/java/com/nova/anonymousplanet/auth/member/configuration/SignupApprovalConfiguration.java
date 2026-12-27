package com.nova.anonymousplanet.auth.member.configuration;

import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.configuration
 * fileName : SignupApprovalConfiguration
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 프로필이 없는 회원과 승인 대기 회원을 막는 인터셉터 등록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      프로필이 없는 회원 막기 추가
 * ==============================================
 */
@Configuration
@RequiredArgsConstructor
public class SignupApprovalConfiguration implements WebMvcConfigurer {

    private final UserProfileRepository userProfileRepository;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 프로필이 없으면 승인도 받을 수 없으므로 먼저 확인한다
        registry.addInterceptor(new ProfileRequiredInterceptor(userProfileRepository)).addPathPatterns(ProfileRequiredInterceptor.PATHS);
        registry.addInterceptor(new SignupApprovalInterceptor()).addPathPatterns(SignupApprovalInterceptor.PATHS);
    }
}
