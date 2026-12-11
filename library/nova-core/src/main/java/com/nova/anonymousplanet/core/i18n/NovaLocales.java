package com.nova.anonymousplanet.core.i18n;

import java.util.List;
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.i18n
 * fileName : NovaLocales
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 지원 언어와 요청 언어 결정 규칙 (게이트웨이·서비스 공통)
 * - 지원 언어: 한국어(ko, 기본), 영어(en), 일본어(ja), 중국어 간체(zh)
 * - 요청의 Accept-Language 헤더에서 지원 언어 중 가장 알맞은 것을 고른다.
 *   예) en-US → en, zh-Hans-CN·zh-TW → zh, "fr;q=0.9, ja;q=0.8" → ja
 * - 헤더가 없거나, 지원하지 않는 언어뿐이거나, 형식이 잘못되면 한국어
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
public final class NovaLocales {

    public static final Locale KOREAN = Locale.KOREAN;
    public static final Locale ENGLISH = Locale.ENGLISH;
    public static final Locale JAPANESE = Locale.JAPANESE;
    public static final Locale CHINESE = Locale.CHINESE; // 간체. 메시지 파일 이름은 _zh

    /** 언어 헤더가 없거나 지원하지 않는 언어일 때 쓰는 기본 언어 */
    public static final Locale DEFAULT = KOREAN;

    /** 지원 언어 (기본 언어가 첫 번째) */
    public static final List<Locale> SUPPORTED = List.of(KOREAN, ENGLISH, JAPANESE, CHINESE);

    private static final List<String> SUPPORTED_TAGS = SUPPORTED.stream().map(Locale::toLanguageTag).toList();

    private NovaLocales() {
    }

    /**
     * Accept-Language 헤더 값에서 지원 언어 하나를 고른다.
     *
     * @param acceptLanguage Accept-Language 헤더 값 (null 가능)
     * @return 지원 언어 중 하나 (못 고르면 {@link #DEFAULT})
     */
    public static Locale resolve(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return DEFAULT;
        }
        try {
            // q 값 순서대로, en-US → en 처럼 뒤를 잘라 가며 지원 언어를 찾는다
            String tag = Locale.lookupTag(Locale.LanguageRange.parse(acceptLanguage), SUPPORTED_TAGS);
            return (tag != null) ? Locale.forLanguageTag(tag) : DEFAULT;
        } catch (IllegalArgumentException e) {
            return DEFAULT; // 형식이 잘못된 헤더
        }
    }
}
