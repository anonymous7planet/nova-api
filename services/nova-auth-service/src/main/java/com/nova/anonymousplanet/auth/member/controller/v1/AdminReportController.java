package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportFileService;
import com.nova.anonymousplanet.auth.member.service.UserReportService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminReportController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 관리 API. 조회와 처리 모두 매니저 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 신고")
@RestController
@RequestMapping("/v1/admin/reports")
@RequiredArgsConstructor
public class AdminReportController {

    private final UserReportService userReportService;
    private final UserReportFileService userReportFileService;

    @Operation(summary = "신고 목록 조회", description = "나중에 접수한 것부터 돌려준다. 조건은 모두 선택이고 함께 쓰면 모두 맞는 것만 나온다. 매니저 이상.")
    @AdminActivity(code = "REPORT_LIST", name = "신고 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<ReportDto.ReportSummary>>> getReports(
            @Parameter(description = "처리 상태 (RECEIVED, ACCEPTED, REJECTED)", example = "RECEIVED") @RequestParam(required = false) ReportStatusCode status,
            @Parameter(description = "사유 (SPAM, ABUSE, THREAT, SEXUAL_HARASSMENT, FAKE_PROFILE, OTHER)", example = "ABUSE")
            @RequestParam(required = false) ReportReasonCode reasonCode,
            @Parameter(description = "신고당한 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @RequestParam(required = false) @Size(max = 40) String reportedUserUuid,
            @Parameter(description = "페이지 번호 (0부터)", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{violation.page.min}") int page,
            @Parameter(description = "한 페이지의 개수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}") int size) {
        return ResponseEntity.ok(NovaResponse.success(
                userReportService.getReports(new ReportDto.SearchQuery(status, reasonCode, reportedUserUuid), page, size)));
    }

    @Operation(summary = "신고 상세 조회", description = "없는 번호면 404(AUTH-404-03). 매니저 이상.")
    @AdminActivity(code = "REPORT_VIEW", name = "신고 상세 조회")
    @GetMapping("/{reportId}")
    public ResponseEntity<NovaResponse<ReportDto.ReportDetail>> getReport(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId) {
        return ResponseEntity.ok(NovaResponse.success(userReportService.getReport(reportId)));
    }

    /** 파일 받기. 응답 본문이 파일이다 (NovaResponse 로 감싸지 않는다) */
    @Operation(summary = "신고 증거 파일 받기",
            description = "상세의 files[].url 로 부른다. 이미지 표시와 내려받기에 함께 쓴다. 없는 파일이면 404(AUTH-404-04). 매니저 이상.")
    @AdminActivity(code = "REPORT_FILE_VIEW", name = "신고 증거 파일 보기")
    @GetMapping("/{reportId}/files/{fileId}")
    public ResponseEntity<byte[]> getFile(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId,
            @Parameter(description = "파일 번호", example = "1") @PathVariable Long fileId) {
        ReportDto.FileContent file = userReportFileService.load(reportId, fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, // 주소를 바로 열어도 브라우저가 실행하지 않고 내려받게 한다
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore()) // 증거 파일은 브라우저에 남기지 않는다
                .body(file.content());
    }

    @Operation(summary = "신고 처리",
            description = "인정하거나 기각하고 메모를 남긴다. 회원을 정지하지는 않으므로 필요하면 회원 정지(관리자 이상)를 따로 부른다. "
                    + "이미 처리한 신고면 409(AUTH-409-10), 없는 번호면 404(AUTH-404-03). 매니저 이상.")
    @AdminActivity(code = "REPORT_HANDLE", name = "신고 처리")
    @PostMapping("/{reportId}/handle")
    public ResponseEntity<NovaResponse<ReportDto.ReportDetail>> handle(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId,
            @RequestBody @Valid NovaRequest<ReportDto.HandleRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userReportService.handle(UserContext.getUserInfo(), reportId, request.body())));
    }
}
