package com.nova.anonymousplanet.logging.configuration;

import com.nova.anonymousplanet.core.filter.FilterOrder;
import com.nova.anonymousplanet.logging.filter.MdcClearFilter;
import com.nova.anonymousplanet.logging.filter.MdcFilter;
import com.nova.anonymousplanet.logging.filter.TraceAndSpanIdFilter;
import jakarta.servlet.Filter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.configuration
 * fileName : NovaLoggingServletAutoConfiguration
 * author : Jinhong Min
 * date : 2025-12-04
 * description :
 * 서블릿(MVC) 앱의 로그 추적 필터 등록
 * - TraceAndSpanIdFilter: trace id(요청 전체)·span id(서비스 구간) 생성
 * - MdcFilter: 요청 헤더의 사용자·기기 정보를 MDC(로그 문맥)에 넣음
 * - MdcClearFilter: 가장 바깥에서 요청 전체를 감싸고, 모든 필터가 끝난 뒤 MDC를 비움
 * 서비스가 같은 이름의 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-04      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환 (FilterConfiguration → 서블릿·리액티브 설정 분리)
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class NovaLoggingServletAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "traceFilterRegistration")
    public FilterRegistrationBean<TraceAndSpanIdFilter> traceFilterRegistration(
            @Value("${spring.application.name:application}") String serviceName) {
        FilterRegistrationBean<TraceAndSpanIdFilter> filter = new FilterRegistrationBean<>(new TraceAndSpanIdFilter(serviceName));
        filter.setOrder(FilterOrder.TRACE_FILTER); // MDC 정리 필터 바로 안쪽
        return filter;
    }

    @Bean
    @ConditionalOnMissingBean(name = "mdcFilterRegistration")
    public FilterRegistrationBean<Filter> mdcFilterRegistration() {
        FilterRegistrationBean<Filter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new MdcFilter());
        reg.setOrder(FilterOrder.MDC_SETUP_FILTER); // 높은 우선순위로 적용 (필요시 조정)
        reg.addUrlPatterns("/*");
        return reg;
    }

    @Bean
    @ConditionalOnMissingBean(name = "mdcClearFilterRegistration")
    public FilterRegistrationBean<Filter> mdcClearFilterRegistration() {
        FilterRegistrationBean<Filter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new MdcClearFilter());
        reg.setOrder(FilterOrder.MDC_CLEAR_FILTER); // 가장 바깥: 모든 필터가 끝난 뒤 정리
        reg.addUrlPatterns("/*");
        return reg;
    }
}
