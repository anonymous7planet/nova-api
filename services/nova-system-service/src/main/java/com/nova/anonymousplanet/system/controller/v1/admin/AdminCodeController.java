package com.nova.anonymousplanet.system.controller.v1.admin;

import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.system.dto.v1.AdminCodeDto;
import com.nova.anonymousplanet.system.service.AdminCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1.admin
 * fileName : AdminCodeController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : DB 공통 코드 관리 API. 서버에 고정된 코드(Enum)는 바꿀 수 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 공통 코드")
@RestController
@RequestMapping("/v1/admin/codes")
@RequiredArgsConstructor
public class AdminCodeController {

    private final AdminCodeService adminCodeService;

    @Operation(summary = "공통 코드 조회", description = "숨긴 코드까지 언어별 이름과 함께 트리 구조로 돌려준다. 없는 그룹이면 빈 배열이다. 최고관리자만.")
    @AdminActivity(code = "CODE_LIST", name = "공통 코드 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<List<AdminCodeDto.CodeResponse>>> getCodes(
            @ParameterObject @ModelAttribute @Valid AdminCodeDto.SearchRequest request) {
        AdminPermissions.requireSuperAdmin(UserContext.getUserInfo());
        return ResponseEntity.ok(NovaResponse.success(adminCodeService.getCodes(request.groupCode())));
    }

    @Operation(summary = "공통 코드 추가", description = "추가하면 바로 화면에 나간다. 이미 있는 코드 ID 면 409(SYSTEM-409-01), 상위 코드가 없거나 다른 그룹이면 400(SYSTEM-400-02). 최고관리자만.")
    @AdminActivity(code = "CODE_CREATE", name = "공통 코드 추가")
    @PostMapping
    public ResponseEntity<NovaResponse<AdminCodeDto.CodeResponse>> create(@RequestBody @Valid NovaRequest<AdminCodeDto.CreateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminCodeService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "공통 코드 수정", description = "이름과 순서를 통째로 바꾼다. 코드 ID·그룹·상위 코드는 바꿀 수 없다. 없는 코드면 404(SYSTEM-404-01). 최고관리자만.")
    @AdminActivity(code = "CODE_UPDATE", name = "공통 코드 수정")
    @PutMapping("/{codeId}")
    public ResponseEntity<NovaResponse<AdminCodeDto.CodeResponse>> update(
            @Parameter(description = "코드 ID", example = "REGION_SEOUL") @PathVariable @Size(max = 20) String codeId,
            @RequestBody @Valid NovaRequest<AdminCodeDto.UpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminCodeService.update(UserContext.getUserInfo(), codeId, request.body())));
    }

    @Operation(summary = "공통 코드 숨김·다시 표시", description = "숨기면 하위 코드까지 화면에서 빠진다. 이미 저장된 값은 그대로다. 없는 코드면 404(SYSTEM-404-01). 최고관리자만.")
    @AdminActivity(code = "CODE_VISIBILITY_CHANGE", name = "공통 코드 숨김·다시 표시")
    @PutMapping("/{codeId}/visibility")
    public ResponseEntity<NovaResponse<AdminCodeDto.CodeResponse>> changeVisibility(
            @Parameter(description = "코드 ID", example = "REGION_SEOUL") @PathVariable @Size(max = 20) String codeId,
            @RequestBody @Valid NovaRequest<AdminCodeDto.VisibilityRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(adminCodeService.changeVisibility(UserContext.getUserInfo(), codeId, request.body().visible())));
    }
}
