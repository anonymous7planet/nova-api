package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import com.nova.anonymousplanet.auth.service.AdminActivityService;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminActivityController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 조회 API. 최고관리자(SYSTEM)만 쓸 수 있다. 수정·삭제 API 는 두지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 활동 기록")
@RestController
@RequestMapping("/v1/admin/activity-logs")
@RequiredArgsConstructor
public class AdminActivityController {

    private final AdminActivityService adminActivityService;

    @Operation(summary = "관리자 활동 기록 조회",
            description = "최신 순. 조건은 모두 선택이고 함께 쓰면 모두 맞는 기록만 나온다. 최고관리자만 볼 수 있다 (다른 권한은 403). 이 조회도 기록에 남는다.")
    @AdminActivity(code = "ACTIVITY_LOG_VIEW", name = "활동 기록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<AdminActivityDto.ActivityResponse>>> getActivities(
            @Parameter(description = "관리자 아이디 (정확히 같은 것)", example = "planet02")
            @RequestParam(required = false) @Size(max = 20) String loginId,
            @Parameter(description = "한 일 코드", example = "MEMBER_SUSPEND")
            @RequestParam(required = false) @Size(max = 50) String action,
            @Parameter(description = "대상 (회원 uuid, 관리자 아이디, 공통 코드 ID)", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @RequestParam(required = false) @Size(max = 40) String target,
            @Parameter(description = "시작 날짜 (포함)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "끝 날짜 (포함)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "페이지 번호 (0부터)", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{violation.page.min}") int page,
            @Parameter(description = "한 페이지의 기록 수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}") int size) {
        return ResponseEntity.ok(NovaResponse.success(adminActivityService.getActivities(UserContext.getUserInfo(),
                new AdminActivityDto.SearchQuery(loginId, action, target, from, to), page, size)));
    }

    @Operation(summary = "관리자 활동 기록 CSV 다운로드",
            description = "조회와 같은 조건의 기록을 CSV 파일로 받는다. 10,000건을 넘으면 400(AUTH-400-11)이니 기간을 줄인다. 최고관리자만 받을 수 있다 (다른 권한은 403). 다운로드도 기록에 남는다.")
    @AdminActivity(code = "ACTIVITY_LOG_EXPORT", name = "활동 기록 CSV 다운로드")
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @Parameter(description = "관리자 아이디 (정확히 같은 것)", example = "planet02")
            @RequestParam(required = false) @Size(max = 20) String loginId,
            @Parameter(description = "한 일 코드", example = "MEMBER_SUSPEND")
            @RequestParam(required = false) @Size(max = 50) String action,
            @Parameter(description = "대상 (회원 uuid, 관리자 아이디, 공통 코드 ID)", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @RequestParam(required = false) @Size(max = 40) String target,
            @Parameter(description = "시작 날짜 (포함)", example = "2026-12-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "끝 날짜 (포함)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] csv = adminActivityService.exportCsv(UserContext.getUserInfo(), new AdminActivityDto.SearchQuery(loginId, action, target, from, to));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"admin-activity-logs.csv\"")
                .body(csv);
    }
}
