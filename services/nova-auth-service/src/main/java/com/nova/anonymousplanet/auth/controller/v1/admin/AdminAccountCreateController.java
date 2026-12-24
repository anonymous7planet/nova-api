package com.nova.anonymousplanet.auth.controller.v1.admin;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.controller.v1.admin
 * fileName : AdminAccountCreateController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 계정 추가 API. 최고관리자(SYSTEM)만 쓸 수 있다 (UserAuthService 가 검사)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 관리자 계정", description = "최고관리자(SYSTEM)가 다른 관리자 계정을 추가한다")
@RestController
@RequestMapping("/v1/admin/accounts")
@RequiredArgsConstructor
public class AdminAccountCreateController {

    private final UserAuthService userAuthService;

    @Operation(summary = "관리자 계정 추가",
            description = "최고관리자만 할 수 있다 (다른 권한은 403). 초기 비밀번호는 서버가 만들어 이 응답에서만 한 번 보여 준다. "
                    + "아이디를 보내지 않으면 아이디도 서버가 만든다. 이미 쓰는 아이디면 409(AUTH-409-07).")
    @AdminActivity(code = "ADMIN_CREATE", name = "관리자 계정 추가")
    @PostMapping
    public ResponseEntity<NovaResponse<AdminAccountDto.CreateResponse>> create(@RequestBody @Valid NovaRequest<AdminAccountDto.CreateRequest> request) {
        AdminAccountDto.CreateResponse response = userAuthService.createAdmin(UserContext.getUserInfo(), request.body());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(NovaResponse.success(response)); // 비밀번호가 브라우저에 저장되지 않게
    }
}
