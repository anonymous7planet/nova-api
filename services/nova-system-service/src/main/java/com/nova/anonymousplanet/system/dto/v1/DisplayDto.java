package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.system.constant.DisplayContentTypeCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonSerialize;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : DisplayDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 화면에 띄울 팝업·배너 응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record DisplayDto() {

    @Schema(description = "지금 띄울 팝업·배너 조건")
    public record ListRequest(
            @Schema(description = "사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_APP", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "로그인했는지. 로그인 전·후에 다른 것을 보여 준다", example = "false", defaultValue = "false")
            Boolean loggedIn
    ) {
        public ListRequest {
            loggedIn = loggedIn != null && loggedIn;
        }
    }

    @Schema(description = "지금 띄울 팝업과 배너. 보여 줄 순서대로 들어 있다")
    public record DisplaysResponse(
            @Schema(description = "팝업 (최대 3개). 앞에서부터 하나씩 띄운다") List<DisplayItem> popups,
            @Schema(description = "띠 배너 (최대 2개)") List<DisplayItem> banners
    ) {
    }

    @Schema(description = "팝업·배너 하나. 글자는 HTML 이 아닌 일반 글자이므로 글자로만 보여 준다")
    public record DisplayItem(
            @Schema(description = "번호. '오늘 하루 보지 않기'를 브라우저에 저장할 때 쓴다", example = "1") Long displayId,
            @Schema(description = "모양 (CENTER_POPUP, BOTTOM_POPUP, TOP_BANNER)", example = "CENTER_POPUP") DisplayShapeCode shape,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목", example = "서버 점검 안내") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "본문. 띠 배너는 없을 수 있다. 줄바꿈이 들어 있을 수 있다", example = "오늘 밤 2시부터 점검합니다.") String content,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "버튼 글자. 버튼이 없으면 null", example = "자세히 보기") String buttonText,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "버튼을 누르면 갈 주소 (/로 시작하거나 https). 글 종류는 버튼이 없으면 null, 이미지 종류는 이미지를 누르면 간다", example = "/notices") String linkUrl,
            @Schema(description = "종류 (TEXT, IMAGE)", example = "TEXT") DisplayContentTypeCode contentType,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "이미지 주소 (게이트웨이 기준). 글 종류면 null. 그 언어의 이미지가 없으면 한국어 이미지다") String imageUrl
    ) {
        public static DisplayItem of(DisplayEntity display, String lang) {
            return new DisplayItem(display.getId(), display.getShape(), display.titleIn(lang), display.contentIn(lang),
                    display.buttonTextIn(lang), display.getLinkUrl(), display.getContentType(),
                    DisplayDto.imageUrl(display.imageIn(lang)));
        }
    }

    /** 파일 이름 → 게이트웨이 기준 주소 */
    static String imageUrl(String fileName) {
        return fileName == null ? null : "/api/system/v1/displays/images/" + fileName;
    }
}
