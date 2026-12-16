package com.nova.anonymousplanet.gateway.i18n;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.i18n.NovaLocales;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.server.ServerWebExchange;

import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.i18n
 * fileName : GatewayErrorMessages
 * author : Jinhong Min
 * date : 2026-12-16
 * description :
 * 게이트웨이가 직접 만드는 오류 응답의 사용자 메시지를 요청 언어로 고른다.
 * - 언어: Accept-Language 에서 지원 언어(ko·en·ja·zh) 하나 ({@link NovaLocales}, 서비스와 같은 규칙)
 * - 문구: 게이트웨이 i18n/errors_&lt;언어&gt; → 공통(nova-core) i18n/nova/errors_&lt;언어&gt; → ErrorCode 의 한국어 메시지
 * - 키: error.&lt;코드&gt; (예: error.GATEWAY-401-04)
 * 서비스의 ErrorMessageResolver(nova-web)와 규칙이 같다. 게이트웨이는 WebFlux 라 nova-web 을 쓸 수 없고,
 * 요청 언어를 스레드(LocaleContextHolder)가 아니라 요청 헤더에서 읽어야 해서 따로 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-16      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class GatewayErrorMessages {

    private static final MessageSource MESSAGES = messageSource();

    /**
     * 오류 코드의 사용자 메시지를 요청 언어로 찾는다. 번역이 없으면 한국어 기본 메시지.
     */
    public static String resolve(ServerWebExchange exchange, ErrorCode errorCode) {
        // Spring Security·예외 처리기는 LocaleGatewayFilter 보다 먼저 응답할 수 있어, 언어를 여기서 직접 고른다
        Locale locale = NovaLocales.resolve(
                exchange.getRequest().getHeaders().getFirst(LogContextCode.ACCEPT_LANGUAGE.getHeaderKey()));
        return MESSAGES.getMessage(errorCode.getMessageKey(), null, errorCode.getMessage(), locale);
    }

    private static MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasenames("classpath:i18n/errors", "classpath:i18n/nova/errors");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false); // 서버 OS 언어에 따라 결과가 달라지지 않도록
        return source;
    }
}
