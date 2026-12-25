package com.nova.anonymousplanet.web.swagger;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.swagger
 * fileName : SwaggerAnnotationVerifier
 * author : Jinhong Min
 * date : 2026-12-22
 * description :
 * 컨트롤러가 Swagger(API 문서) 어노테이션 규칙을 지키는지 검사한다. 각 서비스의 테스트에서 사용한다.
 * - @RestController 마다 @Tag (묶음 이름)
 * - API 메서드(@GetMapping 등)마다 @Operation (요약)
 * - 경로 값·쿼리 값·헤더(@PathVariable, @RequestParam, @RequestHeader)마다 @Parameter (설명)
 * - @Hidden 이 붙은 컨트롤러·메서드는 문서에 나오지 않으므로 검사하지 않는다
 *
 * 사용 예 (테스트)
 * <pre>
 * assertThat(SwaggerAnnotationVerifier.verify("com.nova.anonymousplanet.auth")).isEmpty();
 * </pre>
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SwaggerAnnotationVerifier {

    /**
     * 패키지 아래의 모든 @RestController 를 검사한다.
     *
     * @param basePackage 검사할 패키지 (하위 패키지 포함)
     * @return 규칙 위반 목록. 비어 있으면 통과
     */
    public static List<String> verify(String basePackage) {
        List<String> violations = new ArrayList<>();
        for (Class<?> controller : findControllers(basePackage)) {
            violations.addAll(verify(controller));
        }
        return violations;
    }

    /**
     * 컨트롤러 하나를 검사한다.
     *
     * @return 규칙 위반 목록. 비어 있으면 통과
     */
    public static List<String> verify(Class<?> controller) {
        List<String> violations = new ArrayList<>();
        if (controller.isAnnotationPresent(Hidden.class)) {
            return violations;
        }
        String name = controller.getSimpleName();
        if (!controller.isAnnotationPresent(Tag.class)) {
            violations.add(name + ": @Tag 가 없습니다.");
        }
        Method[] methods = controller.getDeclaredMethods();
        Arrays.sort(methods, Comparator.comparing(Method::getName));
        for (Method method : methods) {
            if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class) || method.isAnnotationPresent(Hidden.class)) {
                continue;
            }
            String api = name + "." + method.getName();
            if (!method.isAnnotationPresent(Operation.class)) {
                violations.add(api + ": @Operation 이 없습니다.");
            }
            for (java.lang.reflect.Parameter parameter : method.getParameters()) {
                boolean described = parameter.isAnnotationPresent(Parameter.class);
                boolean needsDescription = parameter.isAnnotationPresent(PathVariable.class)
                        || parameter.isAnnotationPresent(RequestParam.class)
                        || parameter.isAnnotationPresent(RequestHeader.class);
                if (needsDescription && !described) {
                    violations.add(api + "(" + parameter.getType().getSimpleName() + " " + parameter.getName() + "): @Parameter 가 없습니다.");
                }
                // 검색 조건 DTO 는 항목마다 설명이 있어야 한다
                if (parameter.isAnnotationPresent(ModelAttribute.class) && parameter.getType().isRecord()) {
                    for (Field field : parameter.getType().getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers()) && !field.isAnnotationPresent(Schema.class)) {
                            violations.add(api + "(" + parameter.getType().getSimpleName() + "." + field.getName() + "): @Schema 가 없습니다.");
                        }
                    }
                }
            }
        }
        return violations;
    }

    private static List<Class<?>> findControllers(String basePackage) {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Class<?>> controllers = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents(basePackage)) {
            controllers.add(ClassUtils.resolveClassName(definition.getBeanClassName(), SwaggerAnnotationVerifier.class.getClassLoader()));
        }
        controllers.sort(Comparator.comparing(Class::getName));
        return controllers;
    }
}
