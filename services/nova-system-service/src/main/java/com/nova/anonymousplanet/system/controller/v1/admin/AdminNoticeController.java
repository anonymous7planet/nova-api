package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1.admin
 * fileName : AdminNoticeController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항 관리 API. 조회는 매니저 이상, 바꾸는 것은 관리자 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 공지사항")
@RestController
@RequestMapping("/v1/admin/notices")
@RequiredArgsConstructor
public class AdminNoticeController {

    private final NoticeService noticeService;

    @Operation(summary = "공지사항 목록 조회 (관리자)", description = "숨긴 것까지 나중에 만든 것부터 돌려준다. 조건은 모두 선택이다. 매니저 이상.")
    @AdminActivity(code = "NOTICE_LIST", name = "공지사항 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<NoticeDto.AdminNoticeResponse>>> getNotices(
            @Parameter(description = "노출할 사이트", example = "NOVA_APP") @RequestParam(required = false) DisplaySiteCode site,
            @Parameter(description = "상태 (HIDDEN, SCHEDULED, ACTIVE)", example = "ACTIVE") @RequestParam(required = false) NoticeStatusCode status,
            @Parameter(description = "페이지 번호 (0부터)", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{violation.page.min}") int page,
            @Parameter(description = "한 페이지의 개수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}") int size) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.searchForAdmin(new NoticeDto.SearchQuery(site, status), page, size)));
    }

    @Operation(summary = "공지사항 상세 조회 (관리자)", description = "없는 번호면 404(SYSTEM-404-04). 매니저 이상.")
    @AdminActivity(code = "NOTICE_VIEW", name = "공지사항 상세 조회")
    @GetMapping("/{noticeId}")
    public ResponseEntity<NovaResponse<NoticeDto.AdminNoticeResponse>> getNotice(
            @Parameter(description = "공지사항 번호", example = "1") @PathVariable Long noticeId) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.getForAdmin(noticeId)));
    }

    @Operation(summary = "공지사항 등록", description = "숨긴 상태로 등록된다. 확인한 뒤 공개(/visibility)하면 게시 일시부터 화면에 나간다. 관리자 이상.")
    @AdminActivity(code = "NOTICE_CREATE", name = "공지사항 등록")
    @PostMapping
    public ResponseEntity<NovaResponse<NoticeDto.AdminNoticeResponse>> create(@RequestBody @Valid NovaRequest<NoticeDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "공지사항 수정", description = "공개 여부만 빼고 통째로 바꾼다. 공개 중이면 바로 화면에 반영된다. 없는 번호면 404(SYSTEM-404-04). 관리자 이상.")
    @AdminActivity(code = "NOTICE_UPDATE", name = "공지사항 수정")
    @PutMapping("/{noticeId}")
    public ResponseEntity<NovaResponse<NoticeDto.AdminNoticeResponse>> update(
            @Parameter(description = "공지사항 번호", example = "1") @PathVariable Long noticeId,
            @RequestBody @Valid NovaRequest<NoticeDto.SaveRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(noticeService.update(UserContext.getUserInfo(), noticeId, request.body())));
    }

    @Operation(summary = "공지사항 숨김·공개", description = "숨기면 바로 화면에서 빠진다. 없는 번호면 404(SYSTEM-404-04). 관리자 이상.")
    @AdminActivity(code = "NOTICE_VISIBILITY_CHANGE", name = "공지사항 숨김·공개")
    @PutMapping("/{noticeId}/visibility")
    public ResponseEntity<NovaResponse<NoticeDto.AdminNoticeResponse>> changeVisibility(
            @Parameter(description = "공지사항 번호", example = "1") @PathVariable Long noticeId,
            @RequestBody @Valid NovaRequest<AdminDisplayDto.VisibilityRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(
                noticeService.changeVisibility(UserContext.getUserInfo(), noticeId, request.body().visible())));
    }
}
