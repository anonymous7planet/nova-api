package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.dto.v1.PreferenceDto;
import com.nova.anonymousplanet.member.service.PreferenceService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : PreferenceController
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 내 이상형 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "내 이상형", description = "소개받고 싶은 조건을 정한다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members/me/preference")
@RequiredArgsConstructor
public class PreferenceController {

    private final PreferenceService preferenceService;

    @Operation(summary = "내 이상형", description = "정하지 않은 항목은 없거나 빈 목록이다. 다시 골라야 하는 묶음은 undecidedGroups 로 알려 준다.")
    @GetMapping
    public ResponseEntity<NovaResponse<PreferenceDto.Response>> getPreference(@Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(preferenceService.get(userId)));
    }

    @Operation(summary = "내 이상형 변경", description = "보낸 값으로 모두 바꾼다. 화면에 보이는 항목이 하나라도 비면 400(MEMBER-400-22), 나이가 서비스 범위를 벗어나면 400(MEMBER-400-23). 나이만 꼭 지키고, 나머지는 많이 맞을수록 먼저 소개한다. 이미 나온 오늘의 소개는 바뀌지 않는다.")
    @PutMapping
    public ResponseEntity<NovaResponse<PreferenceDto.Response>> updatePreference(
            @Parameter(hidden = true) @CurrentUserId Long userId, @RequestBody @Valid NovaRequest<PreferenceDto.Preference> request) {
        return ResponseEntity.ok(NovaResponse.success(preferenceService.update(userId, request.body())));
    }

    @Operation(summary = "내 이상형 묶음별 변경", description = "보낸 묶음만 바꾼다. 보낸 묶음에 빈 항목이 있으면 400(MEMBER-400-22). 묶음을 하나도 보내지 않으면 400. 바뀐 이상형 전체를 돌려준다.")
    @PatchMapping
    public ResponseEntity<NovaResponse<PreferenceDto.Response>> patchPreference(
            @Parameter(hidden = true) @CurrentUserId Long userId, @RequestBody @Valid NovaRequest<PreferenceDto.PatchRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(preferenceService.patch(userId, request.body())));
    }
}
