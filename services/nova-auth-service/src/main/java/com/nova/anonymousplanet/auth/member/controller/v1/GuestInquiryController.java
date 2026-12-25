package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.GuestInquiryDto;
import com.nova.anonymousplanet.auth.member.service.GuestInquiryService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.logging.util.ClientUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : GuestInquiryController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 1:1 문의. 로그인 없이 쓴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "비회원 1:1 문의", description = "광고 사이트의 문의와 답변 확인. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/guest-inquiries")
@RequiredArgsConstructor
public class GuestInquiryController {

    private final GuestInquiryService guestInquiryService;

    @Operation(summary = "비회원 문의하기",
            description = "응답의 접수 번호와 조회 비밀번호가 있어야 답변을 볼 수 있다. 답변을 메일로 보내지 않는다. 같은 IP에서 하루 5건을 넘으면 429(AUTH-429-02).")
    @PostMapping
    public ResponseEntity<NovaResponse<GuestInquiryDto.CreateResponse>> create(
            @RequestBody @Valid NovaRequest<GuestInquiryDto.CreateRequest> request, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(NovaResponse.success(guestInquiryService.create(ClientUtils.getClientIp(httpRequest), request.body())));
    }

    /** 조회지만 비밀번호가 주소에 남지 않도록 POST 로 받는다 */
    @Operation(summary = "비회원 문의 답변 확인",
            description = "접수 번호나 비밀번호가 틀리면 어느 쪽인지 알려 주지 않고 404(AUTH-404-11). 한 접수 번호에 10분 안에 5번 틀리면 429(AUTH-429-03).")
    @PostMapping("/lookup")
    public ResponseEntity<NovaResponse<GuestInquiryDto.LookupResponse>> lookup(
            @RequestBody @Valid NovaRequest<GuestInquiryDto.LookupRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(guestInquiryService.lookup(request.body())));
    }
}
