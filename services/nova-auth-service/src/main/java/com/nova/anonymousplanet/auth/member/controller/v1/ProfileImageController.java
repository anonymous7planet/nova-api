package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.auth.member.service.ProfileImageService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : ProfileImageController
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 API (예시 도메인). 전체 교체, 내 사진 목록, 사진 보기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "프로필 사진 (예시)", description = "회원 프로필 사진 1~5장, 소개팅/맞선을 켰으면 3~5장. 서버가 줄여(긴 변 1280px) JPEG로 저장한다. 모두 로그인이 필요하다")
@RestController
@RequestMapping("/v1/members")
@RequiredArgsConstructor
public class ProfileImageController {

    private final ProfileImageService profileImageService;

    /**
     * 사진 전체 교체 (가입 직후 첫 등록도 이것으로 한다)
     */
    @Operation(summary = "내 프로필 사진 전체 교체",
            description = "multipart 의 files 로 사진 1~5장(소개팅/맞선을 켰으면 3~5장, JPEG·PNG, 장당 10MB)을 보낸다. 보낸 순서가 노출 순서이고 첫 장이 대표 사진이다. "
                    + "증명사진이 몇 번째인지 idPhotoOrder 로 보낸다. 소개팅/맞선을 켰는데 없거나 사진 수를 벗어나면 400 AUTH-400-28. "
                    + "개수가 맞지 않으면 400 AUTH-400-08, 사진이 아니거나 깨졌으면 400 AUTH-400-09. 하나라도 잘못되면 아무것도 바뀌지 않는다.")
    @PutMapping(path = "/me/profile-images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NovaResponse<List<ProfileImageDto.ImageResponse>>> replace(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ModelAttribute @Valid ProfileImageDto.ReplaceRequest request) {
        return ResponseEntity.ok(NovaResponse.success(profileImageService.replace(userId, request.files(), request.idPhotoOrder())));
    }

    @Operation(summary = "증명사진 정하기",
            description = "이미 올린 사진 중 한 장을 증명사진으로 정한다. 전에 정한 사진은 풀린다. 내 사진이 아니거나 교체되어 없으면 404 AUTH-404-02.")
    @PutMapping("/me/profile-images/{imageId}/id-photo")
    public ResponseEntity<NovaResponse<List<ProfileImageDto.ImageResponse>>> chooseIdPhoto(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @Parameter(description = "사진 ID", example = "12") @PathVariable Long imageId) {
        return ResponseEntity.ok(NovaResponse.success(profileImageService.chooseIdPhoto(userId, imageId)));
    }

    @Operation(summary = "내 프로필 사진 목록", description = "노출 순서대로 사진 ID, 순서, 대표 여부, 증명사진 여부, 보기 주소를 준다.")
    @GetMapping("/me/profile-images")
    public ResponseEntity<NovaResponse<List<ProfileImageDto.ImageResponse>>> list(
            @Parameter(hidden = true) @CurrentUserId Long userId) {
        return ResponseEntity.ok(NovaResponse.success(profileImageService.list(userId)));
    }

    /**
     * 사진 보기. 응답 본문이 JPEG 파일이다 (NovaResponse 로 감싸지 않는다).
     */
    @Operation(summary = "프로필 사진 보기",
            description = "목록 응답의 url 로 부른다. JPEG 파일을 돌려준다. 교체되어 지금 쓰지 않는 사진이면 404 AUTH-404-02.")
    @GetMapping(path = "/{userUuid}/profile-images/{fileName}", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> view(
            @Parameter(description = "회원 uuid", example = "0f8c1d2e-...") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "파일 이름 (UUID.jpg)", example = "5b1e...jpg") @PathVariable @Size(max = 64) String fileName) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate()) // 파일 이름이 바뀌지 않으므로 하루 동안 다시 받지 않는다
                .body(profileImageService.load(userUuid, fileName));
    }
}
