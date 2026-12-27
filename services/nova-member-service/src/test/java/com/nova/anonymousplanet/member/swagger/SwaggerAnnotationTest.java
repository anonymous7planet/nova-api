package com.nova.anonymousplanet.member.swagger;

import com.nova.anonymousplanet.web.swagger.SwaggerAnnotationVerifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.swagger
 * fileName : SwaggerAnnotationTest
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 모든 API 에 Swagger 설명이 있는지 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
class SwaggerAnnotationTest {

    @Test
    @DisplayName("모든 컨트롤러와 API에 Swagger 설명이 달려 있다")
    void allControllersDocumented() {
        assertThat(SwaggerAnnotationVerifier.verify("com.nova.anonymousplanet.member")).isEmpty();
    }
}
