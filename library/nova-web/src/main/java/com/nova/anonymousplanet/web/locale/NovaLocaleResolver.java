package com.nova.anonymousplanet.web.locale;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.i18n.NovaLocales;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.locale
 * fileName : NovaLocaleResolver
 * author : Jinhong Min
 * date : 2025-12-02
 * description :
 * 요청 언어 결정: Accept-Language 에서 지원 언어(ko·en·ja·zh) 하나를 고른다. 없으면 한국어 ({@link NovaLocales})
 * - 게이트웨이(LocaleGatewayFilter)와 같은 규칙이다. 게이트웨이를 거치면 이미 지원 언어 하나가 들어온다.
 * - 게이트웨이 없이 서비스를 직접 호출해도 같은 결과가 나온다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성
 * 2026-12-11      Jinhong Min      Accept-Language 하나로 통일, 지원 언어로 맞춤
 * ==============================================
 */
public class NovaLocaleResolver extends AcceptHeaderLocaleResolver {

    public NovaLocaleResolver() {
        setDefaultLocale(NovaLocales.DEFAULT);
        setSupportedLocales(NovaLocales.SUPPORTED);
    }

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        return NovaLocales.resolve(request.getHeader(LogContextCode.ACCEPT_LANGUAGE.getHeaderKey()));
    }
}
