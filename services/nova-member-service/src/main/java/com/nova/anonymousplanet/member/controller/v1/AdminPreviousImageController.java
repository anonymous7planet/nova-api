package com.nova.anonymousplanet.member.controller.v1;

import com.nova.anonymousplanet.member.service.ProfileImageService;
import com.nova.anonymousplanet.security.activity.AdminActivity;
import com.nova.anonymousplanet.security.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.controller.v1
 * fileName : AdminPreviousImageController
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 다시 심사할 때 보는 지난 반려 때의 사진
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
public class AdminPreviousImageController {

    private final ProfileImageService profileImageService;

    @Operation(summary = "이전 사진 보기", description = "심사 상세의 previousPhotos 파일 이름으로 부른다. 맞선 회원은 관리자 이상. 승인되면 404(AUTH-404-02).")
    @AdminActivity(code = "MEMBER_PREVIOUS_PHOTO", name = "이전 사진 보기")
    @GetMapping(path = "/{userUuid}/previous-images/{fileName}", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> view(
            @Parameter(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") @PathVariable @Size(max = 40) String userUuid,
            @Parameter(description = "파일 이름", example = "3f2b1c0a-1111-2222-3333-444455556666.jpg") @PathVariable @Size(max = 60) String fileName) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(profileImageService.loadPrevious(UserContext.getUserInfo(), userUuid, fileName));
    }
}
