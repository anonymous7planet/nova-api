package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.service.MatchingWeightService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : AdminMatchingWeightController
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 관리 API (조회는 매니저 이상, 변경은 관리자 이상)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "관리자 - 소개 점수 비율", description = "회원을 소개할 때 관심사·나이·사는 곳·생활 습관을 얼마나 볼지 정한다")
@RestController
@RequestMapping("/v1/admin/matching-weights")
@RequiredArgsConstructor
public class AdminMatchingWeightController {

    private final MatchingWeightService matchingWeightService;

    @Operation(summary = "소개 점수 비율 조회", description = "지금 쓰는 비율을 돌려준다. 매니저 이상.")
    @AdminActivity(code = "MATCHING_WEIGHT_VIEW", name = "소개 점수 비율 조회")
    @GetMapping
    public ResponseEntity<NovaResponse<MatchingWeightDto.WeightResponse>> getWeight() {
        return ResponseEntity.ok(NovaResponse.success(matchingWeightService.getWeight()));
    }

    @Operation(summary = "소개 점수 비율 변경",
            description = "네 비율을 통째로 바꾼다. 더해서 100이 아니면 400(AUTH-400-23). 다음 소개부터 적용되고 이미 나온 소개의 점수는 그대로다. 관리자 이상.")
    @AdminActivity(code = "MATCHING_WEIGHT_CHANGE", name = "소개 점수 비율 변경")
    @PutMapping
    public ResponseEntity<NovaResponse<MatchingWeightDto.WeightResponse>> updateWeight(
            @RequestBody @Valid NovaRequest<MatchingWeightDto.UpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(matchingWeightService.updateWeight(UserContext.getUserInfo(), request.body())));
    }
}
