package com.nova.anonymousplanet.system.controller.v1;

import com.nova.anonymousplanet.sample.region.Regions;
import com.nova.anonymousplanet.core.model.response.NovaResponse;
import com.nova.anonymousplanet.system.dto.v1.CodeResponse;
import com.nova.anonymousplanet.system.dto.v1.CommonCodeResponse;
import com.nova.anonymousplanet.system.service.CodeService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.controller.v1
 * fileName : CodeController
 * author : Jinhong Min
 * date : 2026-01-07
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-07      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      주소 정리: /v1/code/public/system·group → /v1/codes/enums·groups
 * 2026-12-22      Jinhong Min      경로 값 길이 제한(@Size) 추가 (코드 종류 이름 50자, 그룹 코드 20자)
 * 2026-12-23      Jinhong Min      시스템 코드 이름을 요청 언어로 내보낸다는 설명 추가
 * ==============================================
 */
@Tag(name = "공통 코드", description = "화면 선택 목록에 쓰는 코드 조회. 인증 없이 호출한다")
@RestController
@RequestMapping("/v1/codes")
@RequiredArgsConstructor
public class CodeController {

    private final CodeService codeService;

    /**
     * [1] 시스템 전체 Enum 코드 목록 조회
     * @return 각 카테고리별 Enum 코드 리스트 맵
     */
    @Operation(summary = "시스템 코드 전체 조회", description = "서버에 정의된 코드(성별·언어 등) 전체를 종류별로 돌려준다. 이름은 Accept-Language 언어로 나간다.")
    @GetMapping("/enums")
    public ResponseEntity<NovaResponse<Map<String, CodeResponse.EnumCodeResponse<?>>>> getAllSystemCodes() {
        // 변수명: systemCodeMap (복수형 맵)
        Map<String,CodeResponse.EnumCodeResponse<?>> systemCodes = codeService.getAllSystemCodes();
        return ResponseEntity.ok(NovaResponse.success(systemCodes));
    }

    /**
     * [2] 특정 시스템 Enum 코드 항목 조회
     * @param enumName 조회할 항목명 (예: gender, mbti)
     */
    @Operation(summary = "시스템 코드 한 종류 조회", description = "이름으로 코드 한 종류만 돌려준다. 없는 이름이면 404. 이름은 Accept-Language 언어로 나간다.")
    @GetMapping("/enums/{enumName}")
    public ResponseEntity<NovaResponse<CodeResponse.EnumCodeResponse<?>>> getSpecificSystemCodes(
            @Parameter(description = "코드 종류 이름", example = "gender") @PathVariable @Size(max = 50) String enumName) {
        // 변수명: codes (복수형)
        CodeResponse.EnumCodeResponse<?> codes = codeService.getSpecificSystemCode(enumName);
        return ResponseEntity.ok(NovaResponse.success(codes));
    }


    @Operation(summary = "시·도별 구·군 목록", description = "가입·프로필의 사는 곳 선택 목록. 시·도 이름과 구·군 이름을 그대로 저장 요청에 보낸다. 기준일 2026-07-01.")
    @GetMapping("/regions")
    public ResponseEntity<NovaResponse<Map<String, List<String>>>> getRegions() {
        return ResponseEntity.ok(NovaResponse.success(Regions.all()));
    }

    /**
     * [2] DB 공통 코드 그룹 조회 (트리 구조)
     * 취미, 관심사 등 관리자 페이지에서 수정이 가능한 계층형 데이터를 조회할 때 사용합니다.
     */
    @Operation(summary = "DB 공통 코드 그룹 조회", description = "취미·관심사처럼 관리자가 바꿀 수 있는 계층형 코드를 트리 구조로 돌려준다. 이름은 Accept-Language 언어로 나간다.")
    @GetMapping("/groups/{groupCode}")
    public ResponseEntity<NovaResponse<List<CommonCodeResponse>>> getGroupCodes(
            @Parameter(description = "코드 그룹 ID", example = "HOBBY") @PathVariable @Size(max = 20) String groupCode) {
        // en-US, en;q=0.9 같은 값도 지원 언어(ko·en·ja·zh) 하나로 정해진다 (NovaLocaleResolver)
        String lang = LocaleContextHolder.getLocale().getLanguage();
        List<CommonCodeResponse> commonCodes = codeService.getCodeTree(groupCode, lang);
        return ResponseEntity.ok(NovaResponse.success(commonCodes));
    }
}
