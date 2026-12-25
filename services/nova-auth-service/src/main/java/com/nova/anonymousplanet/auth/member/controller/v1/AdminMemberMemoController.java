package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MemberMemoDto;
import com.nova.anonymousplanet.auth.member.service.MemberMemoService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMemberMemoController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 회원 운영 메모 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 회원 메모", description = "관리자끼리만 보는 회원 응대 기록. 회원에게는 보이지 않는다")
@RestController
@RequestMapping("/v1/admin/members/{userUuid}/memos")
@RequiredArgsConstructor
public class AdminMemberMemoController {

    private final MemberMemoService memberMemoService;

    @Operation(summary = "회원 메모 목록 조회", description = "최근에 쓴 것부터 나온다. 없는 회원이면 404(AUTH-404-01). 매니저 이상.")
    @AdminActivity(code = "MEMBER_MEMO_LIST", name = "회원 메모 목록 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<NovaPagingResponse<MemberMemoDto.MemoResponse>>> getMemos(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @ParameterObject @ModelAttribute @Valid MemberMemoDto.PageRequest request) {
        return ResponseEntity.ok(NovaResponse.success(
                memberMemoService.getMemos(UserContext.getUserInfo(), userUuid, request.page(), request.size())));
    }

    @Operation(summary = "회원 메모 쓰기",
            description = "쓴 뒤에는 고칠 수 없다. 회원 한 명에 100개까지이고 넘으면 409(AUTH-409-19), 개인정보를 지운 탈퇴 회원이면 409(AUTH-409-20), "
                    + "없는 회원이면 404(AUTH-404-01). 매니저 이상.")
    @AdminActivity(code = "MEMBER_MEMO_CREATE", name = "회원 메모 쓰기")
    @PostMapping
    public ResponseEntity<NovaResponse<MemberMemoDto.MemoResponse>> create(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @RequestBody @Valid NovaRequest<MemberMemoDto.CreateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(
                memberMemoService.create(UserContext.getUserInfo(), userUuid, request.body().content())));
    }

    @Operation(summary = "회원 메모 삭제",
            description = "쓴 사람과 최고관리자만 지울 수 있다. 그 밖에는 403. 이 회원의 메모가 아니거나 없으면 404(AUTH-404-10). 매니저 이상.")
    @AdminActivity(code = "MEMBER_MEMO_DELETE", name = "회원 메모 삭제")
    @DeleteMapping("/{memoId}")
    public ResponseEntity<NovaResponse<Void>> delete(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "메모 번호", example = "1") @PathVariable Long memoId) {
        memberMemoService.delete(UserContext.getUserInfo(), userUuid, memoId);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
