package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.auth.member.service.UserSanctionService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminSanctionController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자의 회원 제재 조회·취소·영구 정지 결정
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 제재")
@RestController
@RequestMapping("/v1/admin/sanctions")
@RequiredArgsConstructor
public class AdminSanctionController {

    private final UserSanctionService userSanctionService;

    @Operation(summary = "제재 목록 조회", description = "나중에 받은 것부터 돌려준다. 취소한 제재도 나온다. 영구 정지 결정을 기다리는 것은 type=PERMANENT_REVIEW 로 찾는다. 매니저 이상.")
    @AdminActivity(code = "SANCTION_LIST", name = "제재 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<SanctionDto.SanctionResponse>>> getSanctions(
            @Parameter(description = "제재받은 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @RequestParam(required = false) @Size(max = 40) String userUuid,
            @Parameter(description = "제재 종류 (WARNING, SUSPENSION, PERMANENT_REVIEW, PERMANENT)", example = "PERMANENT_REVIEW")
            @RequestParam(required = false) SanctionTypeCode type,
            @Parameter(description = "페이지 번호 (0부터)", example = "0")
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{violation.page.min}") int page,
            @Parameter(description = "한 페이지의 개수 (1~100)", example = "20")
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}") int size) {
        return ResponseEntity.ok(NovaResponse.success(userSanctionService.getSanctions(userUuid, type, page, size)));
    }

    @Operation(summary = "제재 취소",
            description = "점수를 되돌리고, 이 제재 때문에 정지 중이면 풀거나 기간을 줄인다. 관리자 이상(영구 정지는 최고관리자만). "
                    + "이미 취소했으면 409(AUTH-409-12), 없는 번호면 404(AUTH-404-05).")
    @AdminActivity(code = "SANCTION_CANCEL", name = "제재 취소")
    @PostMapping("/{sanctionId}/cancel")
    public ResponseEntity<NovaResponse<SanctionDto.SanctionResponse>> cancel(
            @Parameter(description = "제재 번호", example = "1") @PathVariable Long sanctionId,
            @RequestBody @Valid NovaRequest<SanctionDto.CancelRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(userSanctionService.cancel(UserContext.getUserInfo(), sanctionId, request.body().reason())));
    }

    @Operation(summary = "영구 정지 결정",
            description = "점수가 10점 이상이라 검토 중(PERMANENT_REVIEW)인 제재를 결정한다. false 면 30일 정지로 끝난다. 최고관리자만. "
                    + "검토 중이 아니면 409(AUTH-409-12), 없는 번호면 404(AUTH-404-05).")
    @AdminActivity(code = "SANCTION_PERMANENT", name = "영구 정지 결정")
    @PostMapping("/{sanctionId}/permanent")
    public ResponseEntity<NovaResponse<SanctionDto.SanctionResponse>> decidePermanent(
            @Parameter(description = "제재 번호", example = "1") @PathVariable Long sanctionId,
            @RequestBody @Valid NovaRequest<SanctionDto.PermanentRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(
                userSanctionService.decidePermanent(UserContext.getUserInfo(), sanctionId, request.body().permanent())));
    }
}
