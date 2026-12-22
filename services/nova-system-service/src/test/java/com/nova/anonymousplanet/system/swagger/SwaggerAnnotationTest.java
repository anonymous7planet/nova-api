package com.nova.anonymousplanet.system.swagger;

import com.nova.anonymousplanet.web.swagger.SwaggerAnnotationVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** system 서비스의 모든 API가 Swagger 문서 어노테이션(@Tag·@Operation·@Parameter)을 갖췄는지 확인한다 */
class SwaggerAnnotationTest {

    @Test
    @DisplayName("모든 컨트롤러와 API에 Swagger 설명이 달려 있다")
    void allControllersDocumented() {
        assertThat(SwaggerAnnotationVerifier.verify("com.nova.anonymousplanet.system")).isEmpty();
    }
}
