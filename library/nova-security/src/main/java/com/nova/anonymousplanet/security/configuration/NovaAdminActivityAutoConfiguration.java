package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.security.activity.AdminActivityBodyAdvice;
import com.nova.anonymousplanet.security.activity.AdminActivityInterceptor;
import com.nova.anonymousplanet.security.activity.AdminActivityRecorder;
import com.nova.anonymousplanet.security.activity.OutboxAdminActivityRecorder;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaAdminActivityAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록. AdminActivityRecorder 빈이 있거나 Outbox(nova.kafka.outbox.enabled)를 켠 서비스에서만 동작한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@AutoConfiguration(afterName = "com.nova.anonymousplanet.messaging.configuration.NovaKafkaOutboxAutoConfiguration")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class NovaAdminActivityAutoConfiguration {

    /** 활동 기록 표가 없는 서비스: Outbox 로 auth 에 보낸다 */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(OutboxEventPublisher.class)
    @ConditionalOnBean(OutboxEventPublisher.class)
    static class OutboxRecorderConfiguration {

        @Bean
        @ConditionalOnMissingBean(AdminActivityRecorder.class)
        OutboxAdminActivityRecorder outboxAdminActivityRecorder(OutboxEventPublisher publisher, PlatformTransactionManager transactionManager) {
            return new OutboxAdminActivityRecorder(publisher, new TransactionTemplate(transactionManager));
        }
    }

    @Bean
    @ConditionalOnBean(AdminActivityRecorder.class)
    @ConditionalOnMissingBean
    public AdminActivityBodyAdvice adminActivityBodyAdvice() {
        return new AdminActivityBodyAdvice();
    }

    @Bean
    @ConditionalOnBean(AdminActivityRecorder.class)
    public WebMvcConfigurer adminActivityWebMvcConfigurer(AdminActivityRecorder recorder) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(new AdminActivityInterceptor(recorder))
                        .addPathPatterns("/v1/**")
                        .order(Ordered.HIGHEST_PRECEDENCE); // 권한 검사(NovaAdminAccessInterceptor)가 거절한 요청도 남긴다
            }
        };
    }
}
