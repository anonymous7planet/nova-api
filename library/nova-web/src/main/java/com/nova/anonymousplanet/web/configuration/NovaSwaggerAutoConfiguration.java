package com.nova.anonymousplanet.web.configuration;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.SecurityConstants;
import com.nova.anonymousplanet.core.filter.FilterOrder;
import com.nova.anonymousplanet.core.util.SecretUtils;
import com.nova.anonymousplanet.web.configuration.properties.SwaggerProperties;
import com.nova.anonymousplanet.web.filter.SwaggerKeyFilter;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaSwaggerAutoConfiguration
 * author : Jinhong Min
 * date : 2026-02-25
 * description :
 * 서비스 Swagger(OpenAPI) 문서 설정 (서블릿 앱 전용)
 * - local·dev 프로필이고 nova.swagger.enabled=true일 때만 켜진다.
 * - 문서 요청은 {@link SwaggerKeyFilter}가 Swagger 키 헤더를 검사한다.
 *   이 필터도 이 설정 안에서만 만든다(이전에는 @Component라 Swagger가 꺼진 환경에서도 만들어졌다).
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-25      Jinhong Min      최초 생성 (SwaggerConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환, SwaggerKeyFilter를 이 설정에서 등록
 * 2026-12-14      Jinhong Min      Swagger 키 필수(기본값 제거), Authorize 창: X-Gateway-Secret 대신 X-Nova-Secret
 * ==============================================
 */
@AutoConfiguration(beforeName = "org.springdoc.core.configuration.SpringDocConfiguration")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(OpenAPI.class)
@Profile({"local", "dev"})
@ConditionalOnProperty(prefix = "nova.swagger", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(SwaggerProperties.class)
public class NovaSwaggerAutoConfiguration {

    private static final String BEARER_TOKEN_NAME = "Bearer_Auth";

    @Bean
    @ConditionalOnMissingBean
    public SwaggerKeyFilter swaggerKeyFilter(SwaggerProperties properties) {
        // Swagger 를 켰으면 키가 반드시 있어야 한다 (기본값 없음)
        SecretUtils.require(properties.headerValue(), "nova.swagger.header-value");
        return new SwaggerKeyFilter(properties);
    }

    @Bean
    @ConditionalOnMissingBean(name = "swaggerKeyFilterRegistration")
    public FilterRegistrationBean<SwaggerKeyFilter> swaggerKeyFilterRegistration(SwaggerKeyFilter swaggerKeyFilter) {
        FilterRegistrationBean<SwaggerKeyFilter> registrationBean = new FilterRegistrationBean<>();

        registrationBean.setFilter(swaggerKeyFilter);
        // 필터가 적용될 URL 패턴 명시 (yml 설정과 동기화)
        registrationBean.setUrlPatterns(SecurityConstants.SERVLET_FREE_PATH_PATTERNS);
        // 가장 높은 우선순위로 설정하여 보안 강화
        registrationBean.setOrder(FilterOrder.SWAGGER_KEY_FILTER);

        return registrationBean;
    }

    @Bean
    @Primary
    public SpringDocConfigProperties springDocConfigProperties(SwaggerProperties properties) {
        SpringDocConfigProperties props = new SpringDocConfigProperties();
        SpringDocConfigProperties.ApiDocs apiDocs = new SpringDocConfigProperties.ApiDocs();
        apiDocs.setEnabled(properties.enabled());
        props.setApiDocs(apiDocs);
        return props;
    }

    @Bean
    @Primary
    public SwaggerUiConfigProperties swaggerUiConfigProperties(SwaggerProperties properties) {
        SwaggerUiConfigProperties props = new SwaggerUiConfigProperties();
        props.setEnabled(properties.enabled());
        props.setPath("/swagger-ui.html");
        props.setDisableSwaggerDefaultUrl(true); // Default Swagger Petstore URL 노출 방지
        props.setDisplayRequestDuration(true);   // API 호출 소요 시간 표시
        return props;
    }

    @Bean
    @ConditionalOnMissingBean
    public OpenAPI openAPI(SwaggerProperties properties, @Value("${spring.application.name}") String serviceName) {
        return new OpenAPI()
                .info(apiInfo())
                .servers(List.of(new Server().url("/api/" + serviceName.split("-")[1])))
                .addSecurityItem(new SecurityRequirement()
                        .addList(properties.headerName())
                        .addList(LogContextCode.NOVA_SECRET.getHeaderKey())
                        .addList(BEARER_TOKEN_NAME))
                .components(new Components()
                        // 1. 특정 키 인증 (application.yml 기반)
                        .addSecuritySchemes(properties.headerName(), new SecurityScheme()
                                .name(properties.headerName())
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .description("Swagger 사용을 위한 인증 키를 입력하세요."))

                        // 2. 앱 구분 값 (X-Nova-Secret). "Try it out" 요청은 게이트웨이를 거치므로 필요하다
                        //    (X-Gateway-Secret 은 넣지 않는다: 게이트웨이가 어차피 지우고, 브라우저에 입력할 값이 아니다)
                        .addSecuritySchemes(LogContextCode.NOVA_SECRET.getHeaderKey(), new SecurityScheme()
                                .name(LogContextCode.NOVA_SECRET.getHeaderKey())
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .description("앱 구분 값 (X-Nova-Secret)"))

                        // 3. JWT 인증 (Bearer)
                        .addSecuritySchemes(BEARER_TOKEN_NAME, new SecurityScheme()
                                .name(BEARER_TOKEN_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    private Info apiInfo() {
        return new Info()
                .title("Project Nova - Danby API Document")
                .description("Nova 프로젝트의 통합 API 문서 (Java 21 / Spring Boot 3.4.4)")
                .version("1.0.0")
                .contact(new Contact().name("Nova Development Team"));
    }
}
