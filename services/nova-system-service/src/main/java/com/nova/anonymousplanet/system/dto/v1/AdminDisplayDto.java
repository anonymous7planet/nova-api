package com.nova.anonymousplanet.system.dto.v1;

import org.springframework.web.multipart.MultipartFile;
import com.nova.anonymousplanet.system.constant.DisplayContentTypeCode;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : AdminDisplayDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 팝업·배너 요청·응답. 일시는 모두 한국 시간이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminDisplayDto() {

    /** 한 줄 글자. 줄바꿈 같은 제어 문자를 막는다 */
    static final String LINE_PATTERN = "\\P{Cntrl}*";
    /** 여러 줄 글자. 줄바꿈만 된다 */
    static final String TEXT_PATTERN = "[\\P{Cntrl}\n]*";
    /** 사이트 안의 주소(/로 시작) 또는 https 주소. //다른사이트, /\\다른사이트, javascript: 는 막는다 */
    private static final String LINK_PATTERN = "/(?![/\\\\])[^\\s\\\\\\p{Cntrl}]*|https://[^\\s\\\\\\p{Cntrl}]+";

    @Schema(description = "팝업·배너 등록·수정. 수정은 모든 값을 통째로 바꾼다")
    public record SaveRequest(
            @Schema(description = "노출할 사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_APP")
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "모양 (CENTER_POPUP: 가운데 팝업, BOTTOM_POPUP: 아래 팝업, TOP_BANNER: 띠 배너)", example = "CENTER_POPUP")
            @NotNull(message = "{violation.display.shape.required}")
            DisplayShapeCode shape,
            @Schema(description = "볼 사람 (ALL: 전체, GUEST: 로그인 전, MEMBER: 로그인 후)", example = "ALL")
            @NotNull(message = "{violation.display.audience.required}")
            DisplayAudienceCode audience,
            @Schema(description = "한국어 제목", example = "서버 점검 안내")
            @NotBlank(message = "{violation.display.title.required}")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String title,
            @Schema(description = "영어 제목", example = "Maintenance notice")
            @NotBlank(message = "{violation.display.title.required}")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleEn,
            @Schema(description = "일본어 제목. 비우면 한국어로 보인다", example = "メンテナンスのお知らせ")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleJa,
            @Schema(description = "중국어 제목. 비우면 한국어로 보인다", example = "维护通知")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleZh,
            @Schema(description = "한국어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "오늘 밤 2시부터 점검합니다.")
            @Size(max = 1000, message = "{violation.display.content.size}")
            @Pattern(regexp = TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String content,
            @Schema(description = "영어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "Maintenance starts at 2 AM.")
            @Size(max = 1000, message = "{violation.display.content.size}")
            @Pattern(regexp = TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentEn,
            @Schema(description = "일본어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "深夜2時から点検します。")
            @Size(max = 1000, message = "{violation.display.content.size}")
            @Pattern(regexp = TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentJa,
            @Schema(description = "중국어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "凌晨2点开始维护。")
            @Size(max = 1000, message = "{violation.display.content.size}")
            @Pattern(regexp = TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentZh,
            @Schema(description = "한국어 버튼 글자", example = "자세히 보기")
            @Size(max = 30, message = "{violation.display.buttonText.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String buttonText,
            @Schema(description = "영어 버튼 글자", example = "See more")
            @Size(max = 30, message = "{violation.display.buttonText.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String buttonTextEn,
            @Schema(description = "일본어 버튼 글자. 비우면 한국어로 보인다", example = "詳しく見る")
            @Size(max = 30, message = "{violation.display.buttonText.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String buttonTextJa,
            @Schema(description = "중국어 버튼 글자. 비우면 한국어로 보인다", example = "查看详情")
            @Size(max = 30, message = "{violation.display.buttonText.size}")
            @Pattern(regexp = LINE_PATTERN, message = "{violation.display.line.pattern}")
            String buttonTextZh,
            @Schema(description = "버튼을 누르면 갈 주소. 사이트 안의 주소(/로 시작) 또는 https 주소. 버튼 글자와 함께 넣는다", example = "/notices")
            @Size(max = 500, message = "{violation.display.link.size}")
            @Pattern(regexp = LINK_PATTERN, message = "{violation.display.link.pattern}")
            String linkUrl,
            @Schema(description = "시작 일시 (한국 시간, 포함)", example = "2026-12-24 10:00:00")
            @NotNull(message = "{violation.display.period.required}")
            LocalDateTime startAt,
            @Schema(description = "종료 일시 (한국 시간). 이 시각부터 보이지 않는다", example = "2026-12-31 18:00:00")
            @NotNull(message = "{violation.display.period.required}")
            LocalDateTime endAt,
            @Schema(description = "순서 (1~10). 작은 수가 먼저 나온다. 같으면 최근에 등록한 것이 먼저", example = "1")
            @NotNull(message = "{violation.code.sortOrder.required}")
            @Min(value = 1, message = "{violation.display.sortOrder.range}")
            @Max(value = 10, message = "{violation.display.sortOrder.range}")
            Integer sortOrder,
            @Schema(description = "종류 (TEXT: 글, IMAGE: 이미지). 비우면 글. 만든 뒤에는 바꿀 수 없다. 이미지 종류는 본문·버튼을 저장하지 않는다", example = "TEXT")
            DisplayContentTypeCode contentType
    ) {
        public SaveRequest {
            titleJa = blankToNull(titleJa);
            titleZh = blankToNull(titleZh);
            content = text(content);
            contentEn = text(contentEn);
            contentJa = text(contentJa);
            contentZh = text(contentZh);
            buttonText = blankToNull(buttonText);
            buttonTextEn = blankToNull(buttonTextEn);
            buttonTextJa = blankToNull(buttonTextJa);
            buttonTextZh = blankToNull(buttonTextZh);
            linkUrl = blankToNull(linkUrl);
        }
    }

    @Schema(description = "팝업·배너 이미지 올리기 (multipart)")
    public record ImageRequest(
            @Schema(description = "JPG·PNG, 2MB 까지")
            @NotNull(message = "{violation.display.image.required}")
            MultipartFile file
    ) {
    }

    @Schema(description = "팝업·배너 끄기·다시 켜기")
    public record VisibilityRequest(
            @Schema(description = "true 면 켜기, false 면 끄기", example = "true")
            @NotNull(message = "{violation.code.visible.required}")
            Boolean visible
    ) {
    }

    @Schema(description = "팝업·배너 목록 조건")
    public record SearchRequest(
            @Schema(description = "노출할 사이트", example = "NOVA_APP")
            DisplaySiteCode site,
            @Schema(description = "모양 (CENTER_POPUP, BOTTOM_POPUP, TOP_BANNER)", example = "CENTER_POPUP")
            DisplayShapeCode shape,
            @Schema(description = "상태 (HIDDEN, SCHEDULED, ACTIVE, ENDED)", example = "ACTIVE")
            DisplayStatusCode status,
            @Schema(description = "종류 (TEXT: 글, IMAGE: 이미지)", example = "IMAGE")
            DisplayContentTypeCode contentType,
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public SearchRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }

        public SearchQuery toQuery() {
            return new SearchQuery(site, shape, status, contentType);
        }
    }

    /** 목록 조건. null 은 조건 없음 */
    public record SearchQuery(DisplaySiteCode site, DisplayShapeCode shape, DisplayStatusCode status, DisplayContentTypeCode contentType) {
    }

    @Schema(description = "팝업·배너. 제목·본문·버튼 글자는 HTML 이 아닌 일반 글자이므로 글자로만 보여 준다")
    public record DisplayResponse(
            @Schema(description = "번호", example = "1") Long displayId,
            @Schema(description = "노출할 사이트", example = "NOVA_APP") DisplaySiteCode site,
            @Schema(description = "노출할 사이트 이름", example = "Nova앱") String siteName,
            @Schema(description = "모양", example = "CENTER_POPUP") DisplayShapeCode shape,
            @Schema(description = "볼 사람", example = "ALL") DisplayAudienceCode audience,
            @Schema(description = "지금 상태 (HIDDEN: 꺼짐, SCHEDULED: 예약, ACTIVE: 노출 중, ENDED: 종료)", example = "ACTIVE") DisplayStatusCode status,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 제목") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 제목") String titleEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 제목") String titleJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 제목") String titleZh,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 본문") String content,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 본문") String contentEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 본문") String contentJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 본문") String contentZh,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 버튼 글자") String buttonText,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 버튼 글자") String buttonTextEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 버튼 글자") String buttonTextJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 버튼 글자") String buttonTextZh,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "버튼을 누르면 갈 주소", example = "/notices") String linkUrl,
            @Schema(description = "시작 일시 (한국 시간)", example = "2026-12-24 10:00:00") LocalDateTime startAt,
            @Schema(description = "종료 일시 (한국 시간)", example = "2026-12-31 18:00:00") LocalDateTime endAt,
            @Schema(description = "순서", example = "1") Integer sortOrder,
            @Schema(description = "켜짐 여부. 켜져 있어도 기간이 아니면 화면에 나가지 않는다", example = "true") boolean visible,
            @Schema(description = "종류", example = "TEXT") DisplayContentTypeCode contentType,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "한국어 이미지 주소. 없으면 null") String imageUrl,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "영어 이미지 주소") String imageUrlEn,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "일본어 이미지 주소") String imageUrlJa,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "중국어 이미지 주소") String imageUrlZh
    ) {
        public static DisplayResponse of(DisplayEntity display, LocalDateTime now) {
            return new DisplayResponse(display.getId(), display.getSite(), display.getSite().getDesc(), display.getShape(), display.getAudience(),
                    display.statusAt(now),
                    display.getTitle(), display.getTitleEn(), display.getTitleJa(), display.getTitleZh(),
                    display.getContent(), display.getContentEn(), display.getContentJa(), display.getContentZh(),
                    display.getButtonText(), display.getButtonTextEn(), display.getButtonTextJa(), display.getButtonTextZh(),
                    display.getLinkUrl(), display.getStartAt(), display.getEndAt(), display.getSortOrder(), display.isVisible(), display.getContentType(),
                    DisplayDto.imageUrl(display.getImageKo()), DisplayDto.imageUrl(display.getImageEn()),
                    DisplayDto.imageUrl(display.getImageJa()), DisplayDto.imageUrl(display.getImageZh()));
        }
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** 줄바꿈을 \n 하나로 맞춘다 (Windows 는 \r\n 으로 보낸다) */
    static String text(String value) {
        return blankToNull(value == null ? null : value.replace("\r\n", "\n"));
    }
}
