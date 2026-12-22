package com.nova.anonymousplanet.web.validation;

import com.nova.anonymousplanet.web.configuration.NovaLocaleAutoConfiguration;
import jakarta.validation.Constraint;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.util.ClassUtils;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * ==============================================
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.validation
 * fileName : ValidationMessageVerifier
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 요청 검증 어노테이션(@NotBlank, @Size 등)의 문구가 규칙을 지키는지 검사한다. 각 서비스의 테스트에서 사용한다.
 * - 문구는 직접 쓰지 않고 키로 적는다: message = "{violation.<필드>.<규칙>}"
 * - 키는 4개 언어 파일(errors_ko·en·ja·zh)에 모두 있어야 한다. 없으면 요청 언어에서 키 이름이 그대로 나간다
 * - message 를 적지 않은 기본 문구({jakarta.validation...})는 검증 라이브러리가 언어별로 주므로 통과
 *
 * 사용 예 (테스트)
 * <pre>
 * assertThat(ValidationMessageVerifier.verify("com.nova.anonymousplanet.auth")).isEmpty();
 * </pre>
 * ===============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public final class ValidationMessageVerifier {

    /** 지원 언어 (NovaLocaleResolver 와 같음) */
    public static final List<Locale> SUPPORTED_LOCALES = List.of(Locale.KOREAN, Locale.ENGLISH, Locale.JAPANESE, Locale.CHINESE);

    private static final String KEY_PREFIX = "{violation.";

    private ValidationMessageVerifier() {
    }

    /**
     * 패키지 아래 모든 클래스의 검증 문구를 서비스·공통 메시지 파일과 대조한다.
     *
     * @param basePackage 검사할 패키지 (하위 패키지 포함)
     * @return 규칙 위반 목록. 비어 있으면 통과
     */
    public static List<String> verify(String basePackage) {
        return verify(basePackage, messageSource());
    }

    /**
     * 패키지 아래 모든 클래스의 검증 문구를 주어진 메시지 파일과 대조한다.
     *
     * @return 규칙 위반 목록. 비어 있으면 통과
     */
    public static List<String> verify(String basePackage, MessageSource messageSource) {
        Map<String, String> messages = new TreeMap<>(); // 위치 → message
        for (Class<?> type : findClasses(basePackage)) {
            collect(type, messages);
        }
        List<String> violations = new ArrayList<>();
        messages.forEach((where, message) -> {
            if (!message.startsWith("{")) {
                violations.add(where + ": 문구를 직접 썼습니다. message = \"{violation.<필드>.<규칙>}\" 처럼 키를 적으세요. (" + message + ")");
                return;
            }
            if (!message.startsWith(KEY_PREFIX)) {
                return; // 검증 라이브러리 기본 문구
            }
            String key = message.substring(1, message.length() - 1);
            for (Locale locale : SUPPORTED_LOCALES) {
                if (messageSource.getMessage(key, null, null, locale) == null) {
                    violations.add(where + ": " + key + " 키가 " + locale.getLanguage() + " 메시지 파일에 없습니다.");
                }
            }
        });
        return violations;
    }

    /**
     * 서비스·공통 오류 메시지 파일을 읽는다 (운영 설정과 같은 파일, 다만 키가 없으면 null).
     */
    private static MessageSource messageSource() {
        ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        messageSource.setBasenames(NovaLocaleAutoConfiguration.SERVICE_ERRORS, NovaLocaleAutoConfiguration.SERVICE_MESSAGES,
                NovaLocaleAutoConfiguration.COMMON_ERRORS, NovaLocaleAutoConfiguration.COMMON_MESSAGES);
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setFallbackToSystemLocale(false);
        return messageSource;
    }

    private static void collect(Class<?> type, Map<String, String> messages) {
        String name = type.getName().substring(type.getPackageName().length() + 1);
        for (Field field : type.getDeclaredFields()) {
            collect(field, name + "." + field.getName(), messages);
        }
        // record 의 필드 어노테이션은 같은 이름의 접근 메서드에도 붙으므로 필드에서 한 번만 센다
        Set<String> recordComponents = type.isRecord()
                ? Arrays.stream(type.getRecordComponents()).map(RecordComponent::getName).collect(Collectors.toSet())
                : Set.of();
        for (Method method : type.getDeclaredMethods()) {
            if (method.isSynthetic() || method.isBridge()
                    || (method.getParameterCount() == 0 && recordComponents.contains(method.getName()))) {
                continue;
            }
            collect(method, name + "." + method.getName() + "()", messages);
            for (Parameter parameter : method.getParameters()) {
                collect(parameter, name + "." + method.getName() + "(" + parameter.getName() + ")", messages);
            }
        }
    }

    private static void collect(AnnotatedElement element, String where, Map<String, String> messages) {
        for (Annotation annotation : element.getDeclaredAnnotations()) {
            if (!annotation.annotationType().isAnnotationPresent(Constraint.class)) {
                continue;
            }
            try {
                Object message = annotation.annotationType().getMethod("message").invoke(annotation);
                messages.put(where + " @" + annotation.annotationType().getSimpleName(), String.valueOf(message));
            } catch (ReflectiveOperationException e) {
                // message 속성이 없는 제약은 검사하지 않는다
            }
        }
    }

    private static List<Class<?>> findClasses(String basePackage) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((reader, factory) -> true);
        List<Class<?>> classes = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(basePackage)) {
            classes.add(ClassUtils.resolveClassName(definition.getBeanClassName(), ValidationMessageVerifier.class.getClassLoader()));
        }
        classes.sort(Comparator.comparing(Class::getName));
        return classes;
    }
}
