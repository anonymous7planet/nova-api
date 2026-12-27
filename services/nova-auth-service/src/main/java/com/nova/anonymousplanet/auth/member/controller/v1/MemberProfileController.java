package com.nova.anonymousplanet.auth.member.controller.v1;

import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.auth.member.service.MemberProfileService;
import com.nova.anonymousplanet.core.model.request.NovaRequest;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : MemberProfileController
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 내 정보 보기·프로필 수정 API (예시 도메인). 모두 로그인이 필요하다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      프로필 만들기 추가
 * ==============================================
 */
@Tag(name = "내 정보 (예시)", description = "내 정보 보기와 프로필 수정. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members")
@RequiredArgsConstructor
public class MemberProfileController {

    private final MemberProfileService memberProfileService;

    @Operation(summary = "내 정보 보기", description = "계정 정보(이메일·이름·휴대폰·사는 곳·약관 동의)와 프로필, 관심사, 자기소개를 준다. 수정 화면을 채울 때 쓴다.")
    @GetMapping("/me")
    public ResponseEntity<NovaResponse<MemberProfileDto.MyInfoResponse>> getMyInfo(
            @Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(memberProfileService.getMyInfo(userId)));
    }

    @Operation(summary = "프로필 만들기 (가입 2단계)",
            description = "가입한 뒤 닉네임과 사진 1장, 관심사(선택)를 multipart 로 보내 프로필을 처음 저장한다. 생년월일·성별·사는 곳은 가입할 때 보낸 값을 쓴다. "
                    + "친구찾기만 켜진 상태로 시작하고, 나머지 항목은 프로필 수정으로 채운다. 저장하기 전에는 소개·친구·채팅 같은 회원 기능이 403(AUTH-403-11)이다. "
                    + "이미 있으면 409(AUTH-409-26), 다른 회원과 같은 닉네임이면 409(AUTH-409-03), 사진이 아니거나 깨졌으면 400(AUTH-400-09). 저장한 내 정보를 돌려준다.")
    @PostMapping(path = "/me/profile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NovaResponse<MemberProfileDto.MyInfoResponse>> createProfile(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ModelAttribute @Valid MemberSignupDto.ProfileCreateRequest request) {
        return ResponseEntity.ok(NovaResponse.success(memberProfileService.createProfile(userId, request), "프로필 저장 성공"));
    }

    @Operation(summary = "프로필 수정",
            description = "프로필 전체를 바꾼다 (보내지 않은 항목은 비워진다). 사는 곳과 닉네임만 필수다. 소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400 AUTH-400-27. "
                    + "이름·휴대폰·생년월일·성별·이메일은 바꿀 수 없다. 다른 회원과 같은 닉네임이면 409. 바뀐 내 정보를 돌려준다.")
    @PutMapping("/me/profile")
    public ResponseEntity<NovaResponse<MemberProfileDto.MyInfoResponse>> updateProfile(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<MemberProfileDto.ProfileUpdateRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(memberProfileService.updateProfile(userId, request.body()), "프로필 수정 성공"));
    }

    @Operation(summary = "프로필 묶음별 수정",
            description = "보낸 묶음만 바꾼다. 묶음 안에서 뺀 항목은 비워진다. 묶음을 하나도 보내지 않으면 400. "
                    + "소개팅/맞선을 켠 회원이 채워 둔 필수 항목을 비우면 400(AUTH-400-27)이고 아무것도 바뀌지 않는다. "
                    + "다른 회원과 같은 닉네임이면 409. 바뀐 내 정보를 돌려준다.")
    @PatchMapping("/me/profile")
    public ResponseEntity<NovaResponse<MemberProfileDto.MyInfoResponse>> patchProfile(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @RequestBody @Valid NovaRequest<MemberProfileDto.ProfilePatchRequest> request) {
        return ResponseEntity.ok(NovaResponse.success(memberProfileService.patchProfile(userId, request.body()), "프로필 수정 성공"));
    }
}
