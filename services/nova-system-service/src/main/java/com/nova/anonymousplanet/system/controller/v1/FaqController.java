package com.nova.anonymousplanet.system.controller.v1;

import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.service.FaqService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1
 * fileName : FaqController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ) 화면용 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "자주 묻는 질문(FAQ)", description = "공개한 FAQ. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/faqs")
@RequiredArgsConstructor
public class FaqController {

    private final FaqService faqService;

    @Operation(summary = "FAQ 조회", description = "공개한 것을 보여 줄 순서대로 모두 돌려준다. 글자는 Accept-Language 언어로 나가고, 없으면 한국어다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<FaqDto.FaqItem>>> getFaqs(@ParameterObject @ModelAttribute @Valid FaqDto.ListRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                faqService.getFaqs(request.site(), request.category(), LocaleContextHolder.getLocale().getLanguage())));
    }
}
