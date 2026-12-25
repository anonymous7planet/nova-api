package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.auth.member.service.InquiryService;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : InquiryController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 고객센터 문의 (회원)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "고객센터 문의", description = "운영자에게 문의하고 답변을 확인한다. 로그인이 필요하고, 가입 승인을 기다리는 회원도 쓸 수 있다")
@RestController
@RequestMapping("/v1/inquiries")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @Operation(summary = "문의하기",
            description = "multipart/form-data 로 종류·제목·내용과 첨부 파일(files, 선택, 3개까지, 개당 10MB)을 함께 보낸다. 받는 파일 형식은 회원 신고와 같다. "
                    + "파일이 3개를 넘으면 400(AUTH-400-21), 받을 수 없는 파일이면 400(AUTH-400-16). 하루에 5개까지 할 수 있고 넘으면 429(AUTH-429-02).")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NovaResponse<InquiryDto.Summary>> create(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ModelAttribute @Valid InquiryDto.CreateRequest request) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.create(userId, request)));
    }

    @Operation(summary = "내 문의 목록", description = "최근에 문의한 것부터 준다.")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<InquiryDto.Summary>>> getInquiries(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ParameterObject @ModelAttribute @Valid InquiryDto.PageRequest request) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.getMyInquiries(userId, request.page(), request.size())));
    }

    @Operation(summary = "내 문의 상세", description = "내용, 첨부 파일, 답변을 준다. 내 문의가 아니거나 없으면 404(AUTH-404-09).")
    @GetMapping("/{inquiryId}")
    public ResponseEntity<NovaResponse<InquiryDto.Detail>> getInquiry(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "문의 번호", example = "1") @PathVariable Long inquiryId) {
        return ResponseEntity.ok(NovaResponse.success(inquiryService.getMyInquiry(userId, inquiryId)));
    }

    /** 응답 본문이 파일이다 (NovaResponse 로 감싸지 않는다) */
    @Operation(summary = "내 문의의 첨부 파일 받기", description = "상세의 files[].url 로 부른다. 내 문의가 아니면 404(AUTH-404-09), 없는 파일이면 404(AUTH-404-04).")
    @GetMapping("/{inquiryId}/files/{fileId}")
    public ResponseEntity<byte[]> getFile(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "문의 번호", example = "1") @PathVariable Long inquiryId,
            @Parameter(description = "파일 번호", example = "1") @PathVariable Long fileId) {
        return FileResponses.download(inquiryService.loadMyFile(userId, inquiryId, fileId));
    }
}
