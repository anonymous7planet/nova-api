package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ManualMatchingDto;
import com.nova.anonymousplanet.auth.member.service.ManualMatchingService;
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
 * fileName : AdminManualMatchingController
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 수동 매칭 API (매니저 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 수동 매칭", description = "두 회원을 골라 서로에게 소개한다. 친구 요청과 수락은 회원이 직접 한다")
@RestController
@RequestMapping("/v1/admin")
@RequiredArgsConstructor
public class AdminManualMatchingController {

    private final ManualMatchingService manualMatchingService;

    @Operation(summary = "수동 매칭 후보 조회",
            description = "이 회원과 이어 줄 수 있는 회원을 점수가 높은 순서로 준다. 최근에 로그인한 500명 안에서 고른다. "
                    + "정지·승인 대기 등으로 소개할 수 없는 회원이면 409(AUTH-409-24), 없는 회원이면 404(AUTH-404-01). 관리자 이상.")
    @AdminActivity(code = "MANUAL_MATCHING_CANDIDATES", name = "수동 매칭 후보 조회")
    @GetMapping("/members/{userUuid}/matching-candidates")
    public ResponseEntity<NovaResponse<NovaPagingResponse<ManualMatchingDto.CandidateResponse>>> getCandidates(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @ParameterObject @ModelAttribute @Valid ManualMatchingDto.PageRequest request) {
        return ResponseEntity.ok(NovaResponse.success(manualMatchingService.getCandidates(UserContext.getUserInfo(), userUuid, request.page(), request.size())));
    }

    @Operation(summary = "두 회원 소개",
            description = "두 회원을 서로의 오늘 소개에 넣고 알림을 보낸다. 한쪽에게 이미 소개된 사이면 다른 쪽에만 넣는다. "
                    + "먼저 고른 회원을 소개할 수 없으면 409(AUTH-409-24), 후보가 아닌 회원이면 409(AUTH-409-25), 없는 회원이면 404(AUTH-404-01). 관리자 이상.")
    @AdminActivity(code = "MANUAL_MATCHING_CREATE", name = "두 회원 소개")
    @PostMapping("/manual-matchings")
    public ResponseEntity<NovaResponse<ManualMatchingDto.MatchingResponse>> create(@RequestBody @Valid NovaRequest<ManualMatchingDto.CreateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(manualMatchingService.create(UserContext.getUserInfo(), request.body())));
    }

    @Operation(summary = "수동 매칭 기록 조회", description = "최근에 이어 준 것부터. 프로필을 봤는지, 친구 요청을 보냈는지, 친구가 됐는지 함께 준다. 관리자 이상.")
    @AdminActivity(code = "MANUAL_MATCHING_LIST", name = "수동 매칭 기록 조회")
    @GetMapping("/manual-matchings")
    public ResponseEntity<NovaResponse<NovaPagingResponse<ManualMatchingDto.MatchingResponse>>> getMatchings(
            @ParameterObject @ModelAttribute @Valid ManualMatchingDto.PageRequest request) {
        return ResponseEntity.ok(NovaResponse.success(manualMatchingService.getMatchings(UserContext.getUserInfo(), request.page(), request.size())));
    }
}
