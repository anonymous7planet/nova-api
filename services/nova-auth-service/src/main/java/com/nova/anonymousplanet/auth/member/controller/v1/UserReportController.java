package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
 * fileName : UserReportController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 접수 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "회원 신고", description = "다른 회원 신고. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/reports")
@RequiredArgsConstructor
public class UserReportController {

    private final UserReportService userReportService;

    @Operation(summary = "회원 신고",
            description = "상대에게는 알리지 않는다. 같은 회원은 앞 신고가 처리된 뒤에 다시 신고할 수 있다(처리 전이면 409 AUTH-409-09). "
                    + "본인이면 400(AUTH-400-13), 사유가 OTHER 인데 내용이 없으면 400(AUTH-400-12), 없거나 탈퇴한 회원이면 404(AUTH-404-01).")
    @PostMapping
    public ResponseEntity<NovaResponse<Void>> report(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<ReportDto.CreateRequest> request) {
        userReportService.report(userId, request.body());
        return ResponseEntity.ok(NovaResponse.success());
    }
}
