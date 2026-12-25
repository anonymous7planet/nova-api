package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.service.FaqService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * fileName : AdminFaqController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ) 관리 (조회는 매니저 이상, 변경은 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - FAQ")
@RestController
@RequestMapping("/v1/admin/faqs")
@RequiredArgsConstructor
public class AdminFaqController {

    private final FaqService faqService;

    @Operation(summary = "FAQ 목록 조회 (관리자)", description = "숨긴 것까지 화면에 보이는 순서대로 돌려준다. 조건은 모두 선택이다. 매니저 이상.")
    @AdminActivity(code = "FAQ_LIST", name = "FAQ 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<FaqDto.AdminFaqResponse>>> getFaqs(
            @ParameterObject @ModelAttribute @Valid FaqDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(faqService.searchForAdmin(request.toQuery(), request.page(), request.size())));
    }

    @Operation(summary = "FAQ 상세 조회 (관리자)", description = "없는 번호면 404(SYSTEM-404-05). 매니저 이상.")
    @AdminActivity(code = "FAQ_VIEW", name = "FAQ 상세 조회")
    @GetMapping("/{faqId}")
    public ResponseEntity<NovaResponse<FaqDto.AdminFaqResponse>> getFaq(
            @Parameter(description = "FAQ 번호", example = "1") @PathVariable Long faqId) {
        return ResponseEntity.ok(NovaResponse.success(faqService.getForAdmin(faqId)));
    }

    @Operation(summary = "FAQ 등록", description = "숨긴 상태로 등록된다. 확인한 뒤 공개(/visibility)하면 바로 화면에 나간다. 관리자 이상.")
    @AdminActivity(code = "FAQ_CREATE", name = "FAQ 등록")
    @PostMapping
    public ResponseEntity<NovaResponse<FaqDto.AdminFaqResponse>> create(@RequestBody @Valid NovaRequest<FaqDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(faqService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "FAQ 수정", description = "공개 여부만 빼고 통째로 바꾼다. 공개 중이면 바로 화면에 반영된다. 없는 번호면 404(SYSTEM-404-05). 관리자 이상.")
    @AdminActivity(code = "FAQ_UPDATE", name = "FAQ 수정")
    @PutMapping("/{faqId}")
    public ResponseEntity<NovaResponse<FaqDto.AdminFaqResponse>> update(
            @Parameter(description = "FAQ 번호", example = "1") @PathVariable Long faqId,
            @RequestBody @Valid NovaRequest<FaqDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(faqService.update(UserContext.getUserInfo(), faqId, request.body())));
    }

    @Operation(summary = "FAQ 숨김·공개", description = "숨기면 바로 화면에서 빠진다. 없는 번호면 404(SYSTEM-404-05). 관리자 이상.")
    @AdminActivity(code = "FAQ_VISIBILITY_CHANGE", name = "FAQ 숨김·공개")
    @PutMapping("/{faqId}/visibility")
    public ResponseEntity<NovaResponse<FaqDto.AdminFaqResponse>> changeVisibility(
            @Parameter(description = "FAQ 번호", example = "1") @PathVariable Long faqId,
            @RequestBody @Valid NovaRequest<FaqDto.VisibilityRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(
                faqService.changeVisibility(UserContext.getUserInfo(), faqId, request.body().visible())));
    }

    @Operation(summary = "FAQ 삭제", description = "공개 중이어도 바로 지워지고 되돌릴 수 없다. 화면에서 빼기만 하려면 숨김(/visibility)을 쓴다. 없는 번호면 404(SYSTEM-404-05). 관리자 이상.")
    @AdminActivity(code = "FAQ_DELETE", name = "FAQ 삭제")
    @DeleteMapping("/{faqId}")
    public ResponseEntity<NovaResponse<Void>> delete(
            @Parameter(description = "FAQ 번호", example = "1") @PathVariable Long faqId) {
        faqService.delete(UserContext.getUserInfo(), faqId);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
