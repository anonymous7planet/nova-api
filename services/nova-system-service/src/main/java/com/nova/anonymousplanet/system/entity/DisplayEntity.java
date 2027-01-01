package com.nova.anonymousplanet.system.entity;

import com.nova.anonymousplanet.system.constant.DisplayContentTypeCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.entity
 * fileName : DisplayEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너. 일시는 한국 시간으로 저장한다 (서버 시간대와 관계없이 관리자가 입력한 그대로)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_display", indexes = @Index(name = "idx_display_site_visible_end", columnList = "site_code, visible_yn, end_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DisplayEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "display_id")
    private Long id;

    @Column(name = "site_code", nullable = false, length = 20, comment = "노출할 사이트 (NOVA_APP 등)")
    private DisplaySiteCode site;

    @Column(name = "shape_code", nullable = false, length = 20, comment = "모양 (CENTER_POPUP, BOTTOM_POPUP, TOP_BANNER)")
    private DisplayShapeCode shape;

    @Column(name = "audience_code", nullable = false, length = 20, comment = "볼 사람 (ALL, GUEST, MEMBER)")
    private DisplayAudienceCode audience;

    @Column(name = "title", nullable = false, length = 100, comment = "제목 (한국어)")
    private String title;

    @Column(name = "title_en", nullable = false, length = 100, comment = "제목 (영어)")
    private String titleEn;

    @Column(name = "title_ja", length = 100, comment = "제목 (일본어)")
    private String titleJa;

    @Column(name = "title_zh", length = 100, comment = "제목 (중국어)")
    private String titleZh;

    @Column(name = "content", length = 1000, comment = "본문 (한국어)")
    private String content;

    @Column(name = "content_en", length = 1000, comment = "본문 (영어)")
    private String contentEn;

    @Column(name = "content_ja", length = 1000, comment = "본문 (일본어)")
    private String contentJa;

    @Column(name = "content_zh", length = 1000, comment = "본문 (중국어)")
    private String contentZh;

    @Column(name = "button_text", length = 30, comment = "버튼 글자 (한국어)")
    private String buttonText;

    @Column(name = "button_text_en", length = 30, comment = "버튼 글자 (영어)")
    private String buttonTextEn;

    @Column(name = "button_text_ja", length = 30, comment = "버튼 글자 (일본어)")
    private String buttonTextJa;

    @Column(name = "button_text_zh", length = 30, comment = "버튼 글자 (중국어)")
    private String buttonTextZh;

    @Column(name = "link_url", length = 500, comment = "버튼을 누르면 갈 주소")
    private String linkUrl;

    @Column(name = "content_type_code", nullable = false, length = 10, updatable = false, comment = "종류 (TEXT, IMAGE)")
    private DisplayContentTypeCode contentType;

    @Column(name = "image_ko", length = 50, comment = "한국어 이미지 파일")
    private String imageKo;

    @Column(name = "image_en", length = 50, comment = "영어 이미지 파일")
    private String imageEn;

    @Column(name = "image_ja", length = 50, comment = "일본어 이미지 파일")
    private String imageJa;

    @Column(name = "image_zh", length = 50, comment = "중국어 이미지 파일")
    private String imageZh;

    @Column(name = "start_at", nullable = false, comment = "시작 일시 (한국 시간)")
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false, comment = "종료 일시 (한국 시간)")
    private LocalDateTime endAt;

    @Column(name = "sort_order", nullable = false, comment = "순서 (작은 수가 먼저)")
    private Integer sortOrder;

    @Column(name = "visible_yn", nullable = false, length = 1, comment = "켜짐 여부 (Y/N)")
    private YesNoCode visible;

    /** 새로 만들면 꺼진 상태다. 확인한 뒤 켠다 */
    public static DisplayEntity create(AdminDisplayDto.SaveRequest request) {
        DisplayEntity display = new DisplayEntity();
        display.visible = YesNoCode.NO;
        display.contentType = request.contentType() == null ? DisplayContentTypeCode.TEXT : request.contentType();
        display.update(request);
        return display;
    }

    /** 켜짐 여부만 빼고 통째로 바꾼다 */
    public void update(AdminDisplayDto.SaveRequest request) {
        this.site = request.site();
        this.shape = request.shape();
        this.audience = request.audience();
        this.title = request.title();
        this.titleEn = request.titleEn();
        this.titleJa = request.titleJa();
        this.titleZh = request.titleZh();
        this.content = request.content();
        this.contentEn = request.contentEn();
        this.contentJa = request.contentJa();
        this.contentZh = request.contentZh();
        this.buttonText = request.buttonText();
        this.buttonTextEn = request.buttonTextEn();
        this.buttonTextJa = request.buttonTextJa();
        this.buttonTextZh = request.buttonTextZh();
        this.linkUrl = request.linkUrl();
        this.startAt = request.startAt();
        this.endAt = request.endAt();
        this.sortOrder = request.sortOrder();
        if (isImageType()) { // 이미지 종류는 글을 쓰지 않는다. 링크만 남긴다
            this.content = this.contentEn = this.contentJa = this.contentZh = null;
            this.buttonText = this.buttonTextEn = this.buttonTextJa = this.buttonTextZh = null;
        }
    }

    public boolean isImageType() {
        return contentType == DisplayContentTypeCode.IMAGE;
    }

    /** 그 언어의 이미지를 바꾸고 예전 파일 이름을 돌려준다 (없으면 null). fileName 이 null 이면 지운다 */
    public String changeImage(String lang, String fileName) {
        String old = image(lang);
        switch (lang) {
            case "en" -> imageEn = fileName;
            case "ja" -> imageJa = fileName;
            case "zh" -> imageZh = fileName;
            default -> imageKo = fileName;
        }
        return old;
    }

    private String image(String lang) {
        return switch (lang) {
            case "en" -> imageEn;
            case "ja" -> imageJa;
            case "zh" -> imageZh;
            default -> imageKo;
        };
    }

    /** 그 언어의 이미지가 없으면 한국어 이미지 */
    public String imageIn(String lang) {
        return pick(lang, imageKo, imageEn, imageJa, imageZh);
    }

    public void changeVisibility(boolean visible) {
        this.visible = visible ? YesNoCode.YES : YesNoCode.NO;
    }

    public boolean isVisible() {
        return visible == YesNoCode.YES;
    }

    /** 그 시각(한국 시간)의 상태. 시작 시각은 포함하고 종료 시각은 포함하지 않는다 */
    public DisplayStatusCode statusAt(LocalDateTime now) {
        if (!isVisible()) {
            return DisplayStatusCode.HIDDEN;
        }
        if (now.isBefore(startAt)) {
            return DisplayStatusCode.SCHEDULED;
        }
        return now.isBefore(endAt) ? DisplayStatusCode.ACTIVE : DisplayStatusCode.ENDED;
    }

    public String titleIn(String lang) {
        return pick(lang, title, titleEn, titleJa, titleZh);
    }

    public String contentIn(String lang) {
        return pick(lang, content, contentEn, contentJa, contentZh);
    }

    public String buttonTextIn(String lang) {
        return pick(lang, buttonText, buttonTextEn, buttonTextJa, buttonTextZh);
    }

    /** 그 언어의 글자가 없으면 한국어 */
    static String pick(String lang, String ko, String en, String ja, String zh) {
        String text = switch (lang) {
            case "en" -> en;
            case "ja" -> ja;
            case "zh" -> zh;
            default -> ko;
        };
        return text != null ? text : ko;
    }
}
