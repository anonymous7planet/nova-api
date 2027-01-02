package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.dto.v1.AdminMemberDto;
import com.nova.anonymousplanet.member.service.AdminMemberModeService;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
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
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminMemberModeController
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 관리자의 회원 모드 끝내기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 관리")
@RestController
@RequestMapping("/v1/admin/members")
@RequiredArgsConstructor
public class AdminMemberModeController {

    private final AdminMemberModeService adminMemberModeService;

    @Operation(summary = "회원 모드 끝내기",
            description = "관리자 이상. 소개팅/맞선을 끝내면 승인도 거두고 친구찾기가 켜진다. 남은 모드가 없게 되면 400(MEMBER-400-15).")
    @AdminActivity(code = "MEMBER_MODE_END", name = "회원 모드 끝내기")
    @PostMapping("/{userUuid}/modes/{mode}/end")
    public ResponseEntity<NovaResponse<Void>> end(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "모드 (FRIEND, DATING)", example = "DATING") @PathVariable MemberModeCode mode,
            @RequestBody @Valid NovaRequest<AdminMemberDto.EndModeRequest> request) {
        adminMemberModeService.end(UserContext.getUserInfo(), userUuid, mode);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
