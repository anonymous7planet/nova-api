package com.nova.anonymousplanet.system.controller.v1.admin;

import org.springframework.web.bind.annotation.DeleteMapping;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.MediaType;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.service.AdminDisplayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1.admin
 * fileName : AdminDisplayController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너 관리 API. 조회는 매니저 이상, 바꾸는 것은 관리자 이상. 광고 차단 프로그램이 막지 않도록 주소에 popup·banner 를 쓰지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 팝업·배너")
@RestController
@RequestMapping("/v1/admin/displays")
@RequiredArgsConstructor
public class AdminDisplayController {

    private final AdminDisplayService adminDisplayService;

    @Operation(summary = "팝업·배너 목록 조회", description = "나중에 만든 것부터 돌려준다. 조건은 모두 선택이다. 매니저 이상.")
    @AdminActivity(code = "DISPLAY_LIST", name = "팝업·배너 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<AdminDisplayDto.DisplayResponse>>> getDisplays(
            @ParameterObject @ModelAttribute @Valid AdminDisplayDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                adminDisplayService.getDisplays(request.toQuery(), request.page(), request.size())));
    }

    @Operation(summary = "팝업·배너 상세 조회", description = "없는 번호면 404(SYSTEM-404-03). 매니저 이상.")
    @AdminActivity(code = "DISPLAY_VIEW", name = "팝업·배너 상세 조회")
    @GetMapping("/{displayId}")
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> getDisplay(
            @Parameter(description = "팝업·배너 번호", example = "1") @PathVariable Long displayId) {
        return ResponseEntity.ok(NovaResponse.success(adminDisplayService.getDisplay(displayId)));
    }

    @Operation(summary = "팝업·배너 등록",
            description = "꺼진 상태로 등록된다. 확인한 뒤 켜기(/visibility)를 부르면 기간에 맞춰 화면에 나간다. 종료가 시작보다 빠르거나 같으면 400(SYSTEM-400-03), "
                    + "팝업에 본문이 없으면 400(SYSTEM-400-04), 버튼 글자와 링크 중 하나만 있으면 400(SYSTEM-400-05). 관리자 이상.")
    @AdminActivity(code = "DISPLAY_CREATE", name = "팝업·배너 등록")
    @PostMapping
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> create(@RequestBody @Valid NovaRequest<AdminDisplayDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminDisplayService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "팝업·배너 수정", description = "켜짐 여부만 빼고 통째로 바꾼다. 켜져 있으면 바로 화면에 반영된다. 오류는 등록과 같고, 없는 번호면 404(SYSTEM-404-03). 관리자 이상.")
    @AdminActivity(code = "DISPLAY_UPDATE", name = "팝업·배너 수정")
    @PutMapping("/{displayId}")
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> update(
            @Parameter(description = "팝업·배너 번호", example = "1") @PathVariable Long displayId,
            @RequestBody @Valid NovaRequest<AdminDisplayDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminDisplayService.update(UserContext.getUserInfo(), displayId, request.body())));
    }

    @Operation(summary = "팝업·배너 끄기·다시 켜기", description = "끄면 기간이 남아 있어도 바로 화면에서 빠진다. 없는 번호면 404(SYSTEM-404-03). 관리자 이상.")
    @AdminActivity(code = "DISPLAY_VISIBILITY_CHANGE", name = "팝업·배너 끄기·다시 켜기")
    @PutMapping("/{displayId}/visibility")
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> changeVisibility(
            @Parameter(description = "팝업·배너 번호", example = "1") @PathVariable Long displayId,
            @RequestBody @Valid NovaRequest<AdminDisplayDto.VisibilityRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(
                adminDisplayService.changeVisibility(UserContext.getUserInfo(), displayId, request.body().visible())));
    }

    @Operation(summary = "팝업·배너 이미지 올리기",
            description = "이미지 종류만. 그 언어의 이미지를 바꾼다. JPG·PNG 2MB 까지(SYSTEM-400-07), 글 종류면 SYSTEM-400-08. 관리자 이상.")
    @AdminActivity(code = "DISPLAY_IMAGE_UPLOAD", name = "팝업·배너 이미지 올리기")
    @PutMapping(value = "/{displayId}/images/{lang}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> uploadImage(
            @Parameter(description = "팝업·배너 번호", example = "1") @PathVariable Long displayId,
            @Parameter(description = "언어 (ko, en, ja, zh)", example = "ko") @PathVariable @Pattern(regexp = "ko|en|ja|zh", message = "{violation.display.image.lang}") String lang,
            @ModelAttribute @Valid AdminDisplayDto.ImageRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                adminDisplayService.uploadImage(UserContext.getUserInfo(), displayId, lang, request.file())));
    }

    @Operation(summary = "팝업·배너 이미지 지우기", description = "영어·일본어·중국어만. 지우면 한국어 이미지가 보인다. 관리자 이상.")
    @AdminActivity(code = "DISPLAY_IMAGE_DELETE", name = "팝업·배너 이미지 지우기")
    @DeleteMapping("/{displayId}/images/{lang}")
    public ResponseEntity<NovaResponse<AdminDisplayDto.DisplayResponse>> deleteImage(
            @Parameter(description = "팝업·배너 번호", example = "1") @PathVariable Long displayId,
            @Parameter(description = "언어 (en, ja, zh)", example = "en") @PathVariable @Pattern(regexp = "ko|en|ja|zh", message = "{violation.display.image.lang}") String lang) {
        return ResponseEntity.ok(NovaResponse.success(adminDisplayService.deleteImage(UserContext.getUserInfo(), displayId, lang)));
    }
}
