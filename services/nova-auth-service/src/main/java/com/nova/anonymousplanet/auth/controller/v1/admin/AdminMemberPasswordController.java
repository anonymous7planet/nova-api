package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.MemberPasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminMemberPasswordController
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 비밀번호 초기화 (관리자 이상). /v1/admin/members 는 게이트웨이가 member 로 보내므로 users 를 쓴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 비밀번호")
@RestController
@RequestMapping("/v1/admin/users/{userUuid}/password")
@RequiredArgsConstructor
public class AdminMemberPasswordController {

    private final MemberPasswordResetService memberPasswordResetService;

    @Operation(summary = "회원 비밀번호 초기화",
            description = "지금 비밀번호를 못 쓰게 하고 모든 기기에서 로그아웃시키며 로그인 잠금을 풀고 메일로 알린다. 회원은 '비밀번호 찾기'로 새로 정한다. "
                    + "없거나 로그인할 수 없는 회원은 404, 비밀번호가 없는(소셜) 계정은 400. 관리자 이상.")
    @AdminActivity(code = "MEMBER_PASSWORD_RESET", name = "회원 비밀번호 초기화")
    @PostMapping("/reset")
    public ResponseEntity<NovaResponse<Void>> reset(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<AdminAccountDto.MemberPasswordResetRequest> request) {
        memberPasswordResetService.reset(UserContext.getUserInfo(), userUuid, request.body().reason());
        return ResponseEntity.ok(NovaResponse.success());
    }
}
