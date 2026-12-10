package com.nova.anonymousplanet.web.locale;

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
 * 요청 언어 결정: "N-Lang" 헤더 → Accept-Language 헤더 → 기본 언어 순서로 사용한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-02      Jinhong Min      최초 생성 (LocaleConfiguration 내부 클래스)
 * 2026-12-10      Jinhong Min      별도 클래스로 분리
 * ==============================================
 */
public class NovaLocaleResolver extends AcceptHeaderLocaleResolver {

    public static final String CUSTOM_HEADER = "N-Lang";

    @Override
    public Locale resolveLocale(HttpServletRequest request) {
        String lang = request.getHeader(CUSTOM_HEADER);

        if (lang != null && !lang.isBlank()) {
            return Locale.forLanguageTag(lang);
        }

        return super.resolveLocale(request);
    }
}
