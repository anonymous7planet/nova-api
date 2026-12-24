package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.security.activity.AdminActivity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : AdminActivityAnnotationTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 API 에 활동 기록 이름(@AdminActivity)이 빠지지 않았는지 검사
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminActivityAnnotationTest {

    @Test
    @DisplayName("/v1/admin/** 의 모든 API 에 @AdminActivity 가 있고, 같은 코드는 같은 이름을 쓴다")
    void everyAdminApiHasName() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> missing = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        int adminApis = 0;
        for (var bean : scanner.findCandidateComponents("com.nova.anonymousplanet.auth")) {
            Class<?> type = ClassUtils.resolveClassName(bean.getBeanClassName(), null);
            if (type.isMemberClass()) {
                continue; // 테스트 안의 컨트롤러
            }
            RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(type, RequestMapping.class);
            boolean admin = base != null && base.path().length > 0 && base.path()[0].startsWith("/v1/admin");
            for (Method method : type.getDeclaredMethods()) {
                AdminActivity activity = method.getAnnotation(AdminActivity.class);
                if (activity != null) {
                    assertThat(names.merge(activity.code(), activity.name(), (old, now) -> old)).as(activity.code()).isEqualTo(activity.name());
                }
                if (admin && AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    adminApis++;
                    if (activity == null) {
                        missing.add(type.getSimpleName() + "." + method.getName());
                    }
                }
            }
        }
        assertThat(adminApis).as("검사한 관리자 API 수").isGreaterThan(15);
        assertThat(missing).as("@AdminActivity 가 빠진 관리자 API").isEmpty();
    }
}
