package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportFileService;
import com.nova.anonymousplanet.auth.member.service.UserReportMessageService;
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
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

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
    private final UserReportMessageService userReportMessageService;

    @Operation(summary = "신고 목록 조회", description = "나중에 접수한 것부터 돌려준다. 조건은 모두 선택이고 함께 쓰면 모두 맞는 것만 나온다. 매니저 이상.")
    @AdminActivity(code = "REPORT_LIST", name = "신고 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<ReportDto.ReportSummary>>> getReports(
            @ParameterObject @ModelAttribute @Valid ReportDto.SearchRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                userReportService.getReports(request.toQuery(), request.page(), request.size())));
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

    @Operation(summary = "신고된 대화 보기",
            description = "신고할 때 함께 저장한 두 회원의 최근 대화(최대 50개)를 오래된 것부터 준다. 대화한 적이 없으면 빈 목록, 없는 신고면 404(AUTH-404-03). 매니저 이상.")
    @AdminActivity(code = "REPORT_CHAT_VIEW", name = "신고된 대화 보기")
    @GetMapping("/{reportId}/messages")
    public ResponseEntity<NovaResponse<List<ReportDto.ChatMessage>>> getMessages(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId) {
        return ResponseEntity.ok(NovaResponse.success(userReportMessageService.getMessages(reportId)));
    }

    @Operation(summary = "신고된 대화의 사진 보기", description = "대화의 imageUrl 로 부른다. JPEG 파일을 돌려준다. 없으면 404(AUTH-404-08). 매니저 이상.")
    @AdminActivity(code = "REPORT_CHAT_IMAGE_VIEW", name = "신고된 대화의 사진 보기")
    @GetMapping("/{reportId}/messages/{messageId}/image")
    public ResponseEntity<byte[]> getMessageImage(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId,
            @Parameter(description = "대화 번호", example = "150") @PathVariable Long messageId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore()) // 증거는 브라우저에 남기지 않는다
                .body(userReportMessageService.loadImage(reportId, messageId));
    }

    @Operation(summary = "신고 1차 검토",
            description = "위반이면 위반 항목과 판단 근거를 적어 2차 확인으로 넘기고, 아니면 이유를 적어 기각한다(기각은 여기서 끝난다). "
                    + "위반 항목이 없으면 400(AUTH-400-17), OTHER 인데 점수가 없으면 400(AUTH-400-18), 같은 사건 번호가 잘못되면 400(AUTH-400-19). "
                    + "이미 검토했으면 409(AUTH-409-10), 없는 번호면 404(AUTH-404-03). 매니저 이상.")
    @AdminActivity(code = "REPORT_HANDLE", name = "신고 1차 검토")
    @PostMapping("/{reportId}/handle")
    public ResponseEntity<NovaResponse<ReportDto.ReportDetail>> handle(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId,
            @RequestBody @Valid NovaRequest<ReportDto.HandleRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userReportService.handle(UserContext.getUserInfo(), reportId, request.body())));
    }

    @Operation(summary = "신고 2차 확인",
            description = "1차 검토한 사람이 아닌 관리자 이상(SYSTEM·ADMIN)만 할 수 있다(본인이면 403 AUTH-403-07). "
                    + "확정하면 점수를 더하고 합계에 따라 경고하거나 정지한다. 돌려보내면 다시 접수 상태가 된다. "
                    + "1차 검토 전이면 409(AUTH-409-11), 이미 끝났으면 409(AUTH-409-10), 없는 번호면 404(AUTH-404-03).")
    @AdminActivity(code = "REPORT_CONFIRM", name = "신고 2차 확인")
    @PostMapping("/{reportId}/confirm")
    public ResponseEntity<NovaResponse<ReportDto.ReportDetail>> confirm(
            @Parameter(description = "신고 번호", example = "1") @PathVariable Long reportId,
            @RequestBody @Valid NovaRequest<ReportDto.ConfirmRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userReportService.confirm(UserContext.getUserInfo(), reportId, request.body())));
    }
}
