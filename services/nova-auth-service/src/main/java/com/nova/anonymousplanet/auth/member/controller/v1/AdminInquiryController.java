package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.auth.member.service.InquiryFileService;
import com.nova.anonymousplanet.auth.member.service.InquiryService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminInquiryController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 관리 (매니저 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 고객센터 문의")
@RestController
@RequestMapping("/v1/admin/inquiries")
@RequiredArgsConstructor
public class AdminInquiryController {

    private final InquiryService inquiryService;
    private final InquiryFileService inquiryFileService;

    @Operation(summary = "문의 목록 조회",
            description = "답변하지 않은 문의가 오래 기다린 순서로 먼저 나오고, 그 뒤에 답변한 문의가 최근 순서로 나온다. 조건은 모두 선택이다. "
                    + "24시간이 지나도록 답변하지 않으면 overdue 가 true 다. 매니저 이상.")
    @AdminActivity(code = "INQUIRY_LIST", name = "문의 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<InquiryDto.AdminSummary>>> getInquiries(
            @ParameterObject @ModelAttribute @Valid InquiryDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.getInquiries(request)));
    }

    @Operation(summary = "문의 상세 조회", description = "없는 번호면 404(AUTH-404-09). 매니저 이상.")
    @AdminActivity(code = "INQUIRY_VIEW", name = "문의 상세 조회")
    @GetMapping("/{inquiryId}")
    public ResponseEntity<NovaResponse<InquiryDto.AdminDetail>> getInquiry(
            @Parameter(description = "문의 번호", example = "1") @PathVariable Long inquiryId) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.getInquiry(inquiryId)));
    }

    /** 응답 본문이 파일이다 (NovaResponse 로 감싸지 않는다) */
    @Operation(summary = "문의 첨부 파일 받기", description = "상세의 files[].url 로 부른다. 없는 파일이면 404(AUTH-404-04). 매니저 이상.")
    @AdminActivity(code = "INQUIRY_FILE_VIEW", name = "문의 첨부 파일 보기")
    @GetMapping("/{inquiryId}/files/{fileId}")
    public ResponseEntity<byte[]> getFile(
            @Parameter(description = "문의 번호", example = "1") @PathVariable Long inquiryId,
            @Parameter(description = "파일 번호", example = "1") @PathVariable Long fileId) {
        return FileResponses.download(inquiryFileService.load(inquiryId, fileId));
    }

    @Operation(summary = "문의 답변",
            description = "답변하면 회원의 알림함에 알린다. 한 번만 할 수 있고 고칠 수 없다. 이미 답변했으면 409(AUTH-409-18), 없는 번호면 404(AUTH-404-09). 매니저 이상.")
    @AdminActivity(code = "INQUIRY_ANSWER", name = "문의 답변")
    @PostMapping("/{inquiryId}/answer")
    public ResponseEntity<NovaResponse<InquiryDto.AdminDetail>> answer(
            @Parameter(description = "문의 번호", example = "1") @PathVariable Long inquiryId,
            @RequestBody @Valid NovaRequest<InquiryDto.AnswerRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.answer(UserContext.getUserInfo(), inquiryId, request.body().answer())));
    }
}
