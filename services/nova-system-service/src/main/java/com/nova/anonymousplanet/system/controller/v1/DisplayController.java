package com.nova.anonymousplanet.system.controller.v1;

import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.dto.v1.DisplayDto;
import com.nova.anonymousplanet.system.service.DisplayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @Operation(summary = "지금 띄울 팝업·배너 조회",
            description = "켜져 있고 기간 안인 것만 순서대로 돌려준다. 팝업은 최대 3개, 띠 배너는 최대 2개다. 글자는 Accept-Language 언어로 나가고, 없으면 한국어다.")
    @GetMapping
    public ResponseEntity<NovaResponse<DisplayDto.DisplaysResponse>> getDisplays(
            @Parameter(description = "사이트 (NOVA_APP: Nova앱)", example = "NOVA_APP") @RequestParam DisplaySiteCode site,
            @Parameter(description = "로그인했는지. 로그인 전·후에 다른 것을 보여 준다", example = "false") @RequestParam(defaultValue = "false") boolean loggedIn) {
        return ResponseEntity.ok(NovaResponse.success(
                displayService.getActive(site, loggedIn, LocaleContextHolder.getLocale().getLanguage())));
    }
}
