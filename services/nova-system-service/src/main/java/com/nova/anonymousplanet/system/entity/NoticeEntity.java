package com.nova.anonymousplanet.system.entity;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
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
 * fileName : NoticeEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항. 게시 일시는 한국 시간으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_notice", indexes = @Index(name = "idx_notice_site_visible_publish", columnList = "site_code, visible_yn, publish_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NoticeEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notice_id")
    private Long id;

    @Column(name = "site_code", nullable = false, length = 20, comment = "노출할 사이트 (NOVA_APP 등)")
    private DisplaySiteCode site;

    @Column(name = "title", nullable = false, length = 100, comment = "제목 (한국어)")
    private String title;

    @Column(name = "title_en", nullable = false, length = 100, comment = "제목 (영어)")
    private String titleEn;

    @Column(name = "title_ja", length = 100, comment = "제목 (일본어)")
    private String titleJa;

    @Column(name = "title_zh", length = 100, comment = "제목 (중국어)")
    private String titleZh;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT", comment = "본문 (한국어)")
    private String content;

    @Column(name = "content_en", nullable = false, columnDefinition = "TEXT", comment = "본문 (영어)")
    private String contentEn;

    @Column(name = "content_ja", columnDefinition = "TEXT", comment = "본문 (일본어)")
    private String contentJa;

    @Column(name = "content_zh", columnDefinition = "TEXT", comment = "본문 (중국어)")
    private String contentZh;

    @Column(name = "pinned_yn", nullable = false, length = 1, comment = "맨 위 고정 여부 (Y/N)")
    private YesNoCode pinned;

    @Column(name = "publish_at", nullable = false, comment = "게시 일시 (한국 시간)")
    private LocalDateTime publishAt;

    @Column(name = "visible_yn", nullable = false, length = 1, comment = "공개 여부 (Y/N)")
    private YesNoCode visible;

    /** 새로 만들면 숨긴 상태다. 확인한 뒤 공개한다 */
    public static NoticeEntity create(NoticeDto.SaveRequest request) {
        NoticeEntity notice = new NoticeEntity();
        notice.visible = YesNoCode.NO;
        notice.update(request);
        return notice;
    }

    /** 공개 여부만 빼고 통째로 바꾼다 */
    public void update(NoticeDto.SaveRequest request) {
        this.site = request.site();
        this.title = request.title();
        this.titleEn = request.titleEn();
        this.titleJa = request.titleJa();
        this.titleZh = request.titleZh();
        this.content = request.content();
        this.contentEn = request.contentEn();
        this.contentJa = request.contentJa();
        this.contentZh = request.contentZh();
        this.pinned = request.pinned() ? YesNoCode.YES : YesNoCode.NO;
        this.publishAt = request.publishAt();
    }

    public void changeVisibility(boolean visible) {
        this.visible = visible ? YesNoCode.YES : YesNoCode.NO;
    }

    public boolean isPinned() {
        return pinned == YesNoCode.YES;
    }

    public boolean isVisible() {
        return visible == YesNoCode.YES;
    }

    /** 그 시각(한국 시간)의 상태. 게시 일시를 포함한다 */
    public NoticeStatusCode statusAt(LocalDateTime now) {
        if (!isVisible()) {
            return NoticeStatusCode.HIDDEN;
        }
        return now.isBefore(publishAt) ? NoticeStatusCode.SCHEDULED : NoticeStatusCode.ACTIVE;
    }

    public String titleIn(String lang) {
        return DisplayEntity.pick(lang, title, titleEn, titleJa, titleZh);
    }

    public String contentIn(String lang) {
        return DisplayEntity.pick(lang, content, contentEn, contentJa, contentZh);
    }
}
