package com.nova.anonymousplanet.auth.configuration;

import com.nova.anonymousplanet.auth.activity.AdminActivityInterceptor;
import com.nova.anonymousplanet.auth.service.AdminActivityService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.configuration
 * fileName : AdminActivityConfiguration
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 인터셉터 등록
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Configuration
@RequiredArgsConstructor
public class AdminActivityConfiguration implements WebMvcConfigurer {

    private final AdminActivityService adminActivityService;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminActivityInterceptor(adminActivityService))
                .addPathPatterns("/v1/**")
                .order(Ordered.HIGHEST_PRECEDENCE); // 권한 검사(NovaAdminAccessInterceptor)가 거절한 요청도 남긴다
    }
}
