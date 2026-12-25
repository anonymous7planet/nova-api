package com.nova.anonymousplanet.web.swagger;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/** Swagger 어노테이션 검사 도구가 빠진 어노테이션을 찾아내는지 확인한다 */
class SwaggerAnnotationVerifierTest {

    @Tag(name = "정상")
    @RestController
    static class GoodController {
        @Operation(summary = "조회")
        @GetMapping("/good/{id}")
        public String get(@Parameter(description = "ID") @PathVariable String id) {
            return id;
        }

        // API가 아닌 메서드는 검사하지 않는다
        public String helper() {
            return "";
        }
    }

    @RestController
    static class BadController {
        @GetMapping("/bad/{id}")
        public String get(@PathVariable String id, @RequestHeader("X-Test") String header) {
            return id + header;
        }
    }

    record SearchRequest(@Schema(description = "이름") String name, Integer page) {
    }

    @Tag(name = "검색")
    @RestController
    static class SearchController {
        @Operation(summary = "검색")
        @GetMapping("/search")
        public String search(@ModelAttribute SearchRequest request) {
            return "";
        }
    }

    @Hidden
    @RestController
    static class HiddenController {
        @GetMapping("/hidden")
        public String get() {
            return "";
        }
    }

    @Test
    @DisplayName("어노테이션을 모두 단 컨트롤러는 통과한다")
    void good() {
        assertThat(SwaggerAnnotationVerifier.verify(GoodController.class)).isEmpty();
    }

    @Test
    @DisplayName("@Tag·@Operation·@Parameter가 빠지면 하나씩 모두 알려 준다")
    void bad() {
        assertThat(SwaggerAnnotationVerifier.verify(BadController.class))
                .hasSize(4)
                .anyMatch(v -> v.contains("@Tag"))
                .anyMatch(v -> v.contains("@Operation"))
                .filteredOn(v -> v.contains("@Parameter")).hasSize(2);
    }

    @Test
    @DisplayName("검색 조건 DTO 는 @Schema 가 없는 항목을 알려 준다")
    void searchDto() {
        assertThat(SwaggerAnnotationVerifier.verify(SearchController.class)).singleElement().asString().contains("SearchRequest.page", "@Schema");
    }

    @Test
    @DisplayName("@Hidden 컨트롤러는 문서에 나오지 않으므로 검사하지 않는다")
    void hidden() {
        assertThat(SwaggerAnnotationVerifier.verify(HiddenController.class)).isEmpty();
    }

    @Test
    @DisplayName("패키지로 검사하면 그 아래의 컨트롤러를 모두 찾는다")
    void scanPackage() {
        assertThat(SwaggerAnnotationVerifier.verify("com.nova.anonymousplanet.web.swagger"))
                .isNotEmpty()
                .allMatch(v -> v.startsWith("BadController") || v.startsWith("SearchController"));
    }
}
