package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.RecommendationDto;
import com.nova.anonymousplanet.auth.member.service.RecommendationService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : RecommendationController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 소개 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "회원 소개", description = "하루 3명 소개와 소개된 회원의 프로필. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @Operation(summary = "오늘 소개된 회원",
            description = "이성 회원을 하루 최대 3명 소개한다. 따로 추가된 소개가 있으면 더 많을 수 있다. 한국 시간으로 날짜가 바뀌기 전에는 같은 회원이 나온다. "
                    + "소개할 회원이 모자라거나, 소개한 회원이 정지·탈퇴했거나 차단·신고한 사이가 되면 3명보다 적을 수 있다.")
    @GetMapping
    public ResponseEntity<NovaResponse<List<RecommendationDto.CardResponse>>> getToday(
            @Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(recommendationService.getToday(userId)));
    }

    @Operation(summary = "소개된 회원의 프로필",
            description = "나에게 소개된 회원(지난 소개 포함), 나에게 친구 요청을 보낸 회원, 친구만 볼 수 있다. 그 밖이거나 정지·탈퇴했거나 차단·신고한 사이면 404(AUTH-404-01).")
    @GetMapping("/{userUuid}")
    public ResponseEntity<NovaResponse<RecommendationDto.ProfileResponse>> getProfile(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "소개된 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @PathVariable @Size(max = 40) String userUuid) {
        return ResponseEntity.ok(NovaResponse.success(recommendationService.getProfile(userId, userUuid)));
    }
}
