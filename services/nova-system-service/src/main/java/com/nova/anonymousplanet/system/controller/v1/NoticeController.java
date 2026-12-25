package com.nova.anonymousplanet.system.controller.v1;

import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1
 * fileName : NoticeController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 화면용 공지사항 조회 API. 로그인 없이 부른다 (게이트웨이 설정 nova.security.free-paths)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "공지사항", description = "게시 중인 공지사항. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "공지사항 목록 조회", description = "고정한 것이 먼저, 그다음 최근 게시 순이다. 제목은 Accept-Language 언어로 나가고, 없으면 한국어다.")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<NoticeDto.NoticeItem>>> getNotices(
            @ParameterObject @ModelAttribute @Valid NoticeDto.ListRequest request) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.getNotices(request.site(), request.page(), request.size(), lang())));
    }

    @Operation(summary = "공지사항 상세 조회", description = "없거나 숨겼거나 게시 전이면 404(SYSTEM-404-04).")
    @GetMapping("/{noticeId}")
    public ResponseEntity<NovaResponse<NoticeDto.NoticeResponse>> getNotice(
            @Parameter(description = "공지사항 번호", example = "1") @PathVariable Long noticeId) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.getNotice(noticeId, lang())));
    }

    private static String lang() {
        return LocaleContextHolder.getLocale().getLanguage();
    }
}
