package com.nova.anonymousplanet.system.controller.v1;

import java.time.Duration;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import io.swagger.v3.oas.annotations.Parameter;
import com.nova.anonymousplanet.system.storage.DisplayImageStorage;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.system.dto.v1.DisplayDto;
import com.nova.anonymousplanet.system.service.DisplayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1
 * fileName : DisplayController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 화면에 띄울 팝업·배너 조회 API. 로그인 없이 부른다 (게이트웨이 설정 nova.security.free-paths)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "팝업·배너", description = "지금 화면에 띄울 팝업과 배너. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/displays")
@RequiredArgsConstructor
public class DisplayController {

    private final DisplayService displayService;
    private final DisplayImageStorage imageStorage;

    @Operation(summary = "지금 띄울 팝업·배너 조회",
            description = "켜져 있고 기간 안인 것만 순서대로 돌려준다. 팝업은 최대 3개, 띠 배너는 최대 2개다. 글자는 Accept-Language 언어로 나가고, 없으면 한국어다.")
    @GetMapping
    public ResponseEntity<NovaResponse<DisplayDto.DisplaysResponse>> getDisplays(
            @ParameterObject @ModelAttribute @Valid DisplayDto.ListRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                displayService.getActive(request.site(), request.loggedIn(), LocaleContextHolder.getLocale().getLanguage())));
    }

    @Operation(summary = "팝업·배너 이미지", description = "인증 없이 부른다. 없으면 404. 파일 이름은 바뀌지 않으므로 오래 캐시해도 된다.")
    @GetMapping("/images/{fileName}")
    public ResponseEntity<byte[]> getImage(
            @Parameter(description = "파일 이름", example = "0f8fad5b-d9cb-469f-a165-70867728950e.jpg") @PathVariable String fileName) {
        return imageStorage.load(fileName)
                .map(content -> ResponseEntity.ok()
                        .contentType(fileName.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                        .header("X-Content-Type-Options", "nosniff")
                        .body(content))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
