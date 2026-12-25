package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.SanctionDto;
import com.nova.anonymousplanet.auth.member.service.UserSanctionService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : UserSanctionController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원이 받은 경고·정지 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 제재")
@RestController
@RequestMapping("/v1/members/me/sanctions")
@RequiredArgsConstructor
public class UserSanctionController {

    private final UserSanctionService userSanctionService;

    @Operation(summary = "내 제재 조회", description = "내가 받은 경고·정지와 최근 2년 위반 점수. 누가 신고했는지는 알려 주지 않는다.")
    @GetMapping
    public ResponseEntity<NovaResponse<SanctionDto.MySanctions>> getMySanctions(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(userSanctionService.getMySanctions(userId)));
    }
}
