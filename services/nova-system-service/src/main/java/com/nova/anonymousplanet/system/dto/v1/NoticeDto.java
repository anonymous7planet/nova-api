package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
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
 * fileName : NoticeDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항 요청·응답. 일시는 모두 한국 시간이고, 글자는 HTML 이 아닌 일반 글자다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record NoticeDto() {

    @Schema(description = "공지사항 등록·수정. 수정은 모든 값을 통째로 바꾼다")
    public record SaveRequest(
            @Schema(description = "노출할 사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_APP")
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "한국어 제목", example = "서비스 점검 안내")
            @NotBlank(message = "{violation.display.title.required}")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.display.line.pattern}")
            String title,
            @Schema(description = "영어 제목", example = "Maintenance notice")
            @NotBlank(message = "{violation.display.title.required}")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleEn,
            @Schema(description = "일본어 제목. 비우면 한국어로 보인다", example = "メンテナンスのお知らせ")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleJa,
            @Schema(description = "중국어 제목. 비우면 한국어로 보인다", example = "维护通知")
            @Size(max = 100, message = "{violation.display.title.size}")
            @Pattern(regexp = AdminDisplayDto.LINE_PATTERN, message = "{violation.display.line.pattern}")
            String titleZh,
            @Schema(description = "한국어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "12월 31일 새벽 2시부터 점검합니다.")
            @NotBlank(message = "{violation.notice.content.required}")
            @Size(max = 5000, message = "{violation.display.content.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String content,
            @Schema(description = "영어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다", example = "Maintenance starts at 2 AM on December 31.")
            @NotBlank(message = "{violation.notice.content.required}")
            @Size(max = 5000, message = "{violation.display.content.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentEn,
            @Schema(description = "일본어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "12月31日午前2時から点検します。")
            @Size(max = 5000, message = "{violation.display.content.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentJa,
            @Schema(description = "중국어 본문. 줄바꿈만 되고 HTML 은 글자 그대로 보인다. 비우면 한국어로 보인다", example = "12月31日凌晨2点开始维护。")
            @Size(max = 5000, message = "{violation.display.content.size}")
            @Pattern(regexp = AdminDisplayDto.TEXT_PATTERN, message = "{violation.display.content.pattern}")
            String contentZh,
            @Schema(description = "맨 위에 고정할지", example = "false")
            @NotNull(message = "{violation.notice.pinned.required}")
            Boolean pinned,
            @Schema(description = "게시 일시 (한국 시간). 공개로 바꿔도 이 시각부터 보인다", example = "2026-12-24 10:00:00")
            @NotNull(message = "{violation.notice.publishAt.required}")
            LocalDateTime publishAt
    ) {
        public SaveRequest {
            titleJa = AdminDisplayDto.blankToNull(titleJa);
            titleZh = AdminDisplayDto.blankToNull(titleZh);
            content = AdminDisplayDto.text(content);
            contentEn = AdminDisplayDto.text(contentEn);
            contentJa = AdminDisplayDto.text(contentJa);
            contentZh = AdminDisplayDto.text(contentZh);
        }
    }

    @Schema(description = "공지사항 숨김·공개")
    public record VisibilityRequest(
            @Schema(description = "true 면 공개, false 면 숨김", example = "true")
            @NotNull(message = "{violation.code.visible.required}")
            Boolean visible
    ) {
    }

    @Schema(description = "화면용 공지사항 목록 조건")
    public record ListRequest(
            @Schema(description = "사이트 (NOVA_APP: Nova앱, NOVA_WEB: Nova 광고 사이트)", example = "NOVA_APP", requiredMode = Schema.RequiredMode.REQUIRED)
            @NotNull(message = "{violation.display.site.required}")
            DisplaySiteCode site,
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public ListRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    @Schema(description = "관리자 공지사항 목록 조건")
    public record SearchRequest(
            @Schema(description = "노출할 사이트", example = "NOVA_APP")
            DisplaySiteCode site,
            @Schema(description = "상태 (HIDDEN, SCHEDULED, ACTIVE)", example = "ACTIVE")
            NoticeStatusCode status,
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
            return new SearchQuery(site, status);
        }
    }

    /** 관리자 목록 조건. null 은 조건 없음 */
    public record SearchQuery(DisplaySiteCode site, NoticeStatusCode status) {
    }

    @Schema(description = "관리자용 공지사항")
    public record AdminNoticeResponse(
            @Schema(description = "번호", example = "1") Long noticeId,
            @Schema(description = "노출할 사이트", example = "NOVA_APP") DisplaySiteCode site,
            @Schema(description = "노출할 사이트 이름", example = "Nova앱") String siteName,
            @Schema(description = "지금 상태 (HIDDEN: 숨김, SCHEDULED: 예약, ACTIVE: 게시 중)", example = "ACTIVE") NoticeStatusCode status,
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
            @Schema(description = "맨 위 고정 여부", example = "false") boolean pinned,
            @Schema(description = "게시 일시 (한국 시간)", example = "2026-12-24 10:00:00") LocalDateTime publishAt,
            @Schema(description = "공개 여부. 공개여도 게시 일시 전이면 보이지 않는다", example = "true") boolean visible
    ) {
        public static AdminNoticeResponse of(NoticeEntity notice, LocalDateTime now) {
            return new AdminNoticeResponse(notice.getId(), notice.getSite(), notice.getSite().getDesc(), notice.statusAt(now),
                    notice.getTitle(), notice.getTitleEn(), notice.getTitleJa(), notice.getTitleZh(),
                    notice.getContent(), notice.getContentEn(), notice.getContentJa(), notice.getContentZh(),
                    notice.isPinned(), notice.getPublishAt(), notice.isVisible());
        }
    }

    @Schema(description = "화면용 공지사항 목록의 한 줄")
    public record NoticeItem(
            @Schema(description = "번호", example = "1") Long noticeId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목", example = "서비스 점검 안내") String title,
            @Schema(description = "맨 위 고정 여부", example = "false") boolean pinned,
            @Schema(description = "게시 일시 (한국 시간)", example = "2026-12-24 10:00:00") LocalDateTime publishAt
    ) {
        public static NoticeItem of(NoticeEntity notice, String lang) {
            return new NoticeItem(notice.getId(), notice.titleIn(lang), notice.isPinned(), notice.getPublishAt());
        }
    }

    @Schema(description = "화면용 공지사항 상세")
    public record NoticeResponse(
            @Schema(description = "번호", example = "1") Long noticeId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "제목", example = "서비스 점검 안내") String title,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "본문. 줄바꿈이 들어 있을 수 있다", example = "12월 31일 새벽 2시부터 점검합니다.") String content,
            @Schema(description = "맨 위 고정 여부", example = "false") boolean pinned,
            @Schema(description = "게시 일시 (한국 시간)", example = "2026-12-24 10:00:00") LocalDateTime publishAt
    ) {
        public static NoticeResponse of(NoticeEntity notice, String lang) {
            return new NoticeResponse(notice.getId(), notice.titleIn(lang), notice.contentIn(lang), notice.isPinned(), notice.getPublishAt());
        }
    }
}
