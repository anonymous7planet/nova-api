package com.nova.anonymousplanet.auth.member.controller.v1;

import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.service.UserReportService;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.security.annotation.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.controller.v1
 * fileName : UserReportController
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 접수 API
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Tag(name = "회원 신고", description = "다른 회원 신고. 로그인이 필요하다")
@RestController
@RequestMapping("/v1/reports")
@RequiredArgsConstructor
public class UserReportController {

    private final UserReportService userReportService;

    @Operation(summary = "회원 신고",
            description = "multipart/form-data 로 신고 내용과 증거 파일(files)을 함께 보낸다. 파일은 1~5개, 개당 10MB 까지. "
                    + "이미지(jpg·png·gif·webp·heic), 음성(mp3·m4a·wav·ogg·aac·amr), 영상(mp4·mov·3gp·webm), pdf, txt 만 받는다. "
                    + "개수가 맞지 않으면 400(AUTH-400-15), 받을 수 없는 파일이면 400(AUTH-400-16). 상대에게는 알리지 않는다. 같은 회원은 앞 신고가 처리된 뒤에 다시 신고할 수 있다(처리 전이면 409 AUTH-409-09). "
                    + "본인이면 400(AUTH-400-13), 사유가 OTHER 인데 내용이 없으면 400(AUTH-400-12), 없거나 탈퇴한 회원이면 404(AUTH-404-01).")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<NovaResponse<Void>> report(
            @Parameter(hidden = true) @CurrentUserId Long userId,
            @ModelAttribute @Valid ReportDto.CreateRequest request,
            @Parameter(description = "증거 파일 1~5개") @RequestPart(name = "files", required = false) List<MultipartFile> files) {
        userReportService.report(userId, request, files);
        return ResponseEntity.ok(NovaResponse.success());
    }
}
