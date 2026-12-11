package com.nova.anonymousplanet.core.constant.error;

import com.nova.anonymousplanet.core.i18n.NovaLocales;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.constant.error
 * fileName : ErrorMessageFileVerifier
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 오류 메시지 번역 파일(errors_<언어>.properties)이 ErrorCode enum 과 맞는지 검사한다. 각 모듈의 테스트에서 사용한다.
 * - 기본 언어(한국어)를 뺀 지원 언어(en·ja·zh)마다 파일이 있다
 * - enum 의 모든 코드에 번역이 있다 (키: error.<코드>)
 * - 이 모듈 접두사의 키 중 enum 에 없는 코드가 없다 (코드를 지우거나 바꾸면 파일도 함께 고치도록)
 * - 번역의 {} 개수가 한국어 기본 메시지와 같다 (값이 빠지거나 남지 않도록)
 * - 한국어 파일(errors_ko)에는 오류 키를 쓰지 않는다 (한국어 원본은 ErrorCode)
 *
 * 사용 예 (테스트)
 * assertEquals(List.of(), ErrorMessageFileVerifier.verify(AuthErrorCode.class, "AUTH", "i18n/errors"));
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ErrorMessageFileVerifier {

    private static final String KEY_PREFIX = "error.";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{}");

    /**
     * @param enumType     검사할 ErrorCode enum
     * @param modulePrefix 모듈 접두사 (예: AUTH, COMMON)
     * @param basename     클래스패스 기준 파일 이름 앞부분 (서비스: i18n/errors, 공통: i18n/nova/errors)
     * @return 위반 목록 (없으면 빈 리스트)
     */
    public static <E extends Enum<E> & ErrorCode> List<String> verify(Class<E> enumType, String modulePrefix, String basename) {
        List<String> violations = new ArrayList<>();
        E[] codes = enumType.getEnumConstants();

        Properties korean = load(basename + "_" + NovaLocales.DEFAULT.toLanguageTag());
        if (korean != null) {
            korean.stringPropertyNames().stream().filter(k -> k.startsWith(KEY_PREFIX)).sorted()
                    .forEach(k -> violations.add(file(basename, NovaLocales.DEFAULT) + ": 한국어 원본은 ErrorCode 입니다. 키를 지우세요 - " + k));
        }

        for (Locale locale : NovaLocales.SUPPORTED) {
            if (locale.equals(NovaLocales.DEFAULT)) {
                continue;
            }
            String file = file(basename, locale);
            Properties messages = load(basename + "_" + locale.toLanguageTag());
            if (messages == null) {
                violations.add(file + ": 파일이 없음");
                continue;
            }

            Set<String> expected = new TreeSet<>();
            for (E code : codes) {
                String key = code.getMessageKey();
                expected.add(key);
                String translated = messages.getProperty(key);
                if (translated == null || translated.isBlank()) {
                    violations.add(file + ": 번역 없음 - " + key);
                } else if (count(translated) != count(code.getMessage())) {
                    violations.add(file + ": {} 개수가 한국어 메시지와 다름 - " + key
                            + " (" + count(translated) + " != " + count(code.getMessage()) + ")");
                }
            }

            String ownPrefix = KEY_PREFIX + modulePrefix + "-";
            new TreeSet<>(messages.stringPropertyNames()).stream()
                    .filter(k -> k.startsWith(ownPrefix) && !expected.contains(k))
                    .forEach(k -> violations.add(file + ": " + enumType.getSimpleName() + "에 없는 코드 - " + k));
        }
        return violations;
    }

    private static String file(String basename, Locale locale) {
        return basename + "_" + locale.toLanguageTag() + ".properties";
    }

    private static Properties load(String name) {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream in = loader.getResourceAsStream(name + ".properties")) {
            if (in == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties;
        } catch (IOException e) {
            throw new IllegalStateException("메시지 파일을 읽지 못했습니다: " + name, e);
        }
    }

    private static int count(String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
