package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.NoticeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : NoticeService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공지사항. 화면용 조회는 누구나, 관리자 조회는 매니저 이상(NovaAdminAccessInterceptor), 바꾸는 것은 관리자 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class NoticeService {

    /** 고정한 것 먼저(Y > N), 그다음 최근 게시 순 */
    private static final Sort PINNED_FIRST = Sort.by(Sort.Direction.DESC, "pinned", "publishAt", "id");
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    private final NoticeRepository noticeRepository;
    private final Clock clock;

    // ---------- 화면용 ----------

    @Transactional(readOnly = true)
    public NovaPagingResponse<NoticeDto.NoticeItem> getNotices(DisplaySiteCode site, int page, int size, String lang) {
        return NovaPagingUtils.from(noticeRepository.findAll(
                        NoticeRepository.matches(new NoticeDto.SearchQuery(site, NoticeStatusCode.ACTIVE), now()), PageRequest.of(page, size, PINNED_FIRST)),
                notice -> NoticeDto.NoticeItem.of(notice, lang));
    }

    /** 숨겼거나 게시 전이면 없는 것과 똑같이 404 다 */
    @Transactional(readOnly = true)
    public NoticeDto.NoticeResponse getNotice(Long noticeId, String lang) {
        NoticeEntity notice = find(noticeId);
        if (notice.statusAt(now()) != NoticeStatusCode.ACTIVE) {
            throw notFound(noticeId);
        }
        return NoticeDto.NoticeResponse.of(notice, lang);
    }

    // ---------- 관리자용 ----------

    @Transactional(readOnly = true)
    public NovaPagingResponse<NoticeDto.AdminNoticeResponse> searchForAdmin(NoticeDto.SearchQuery query, int page, int size) {
        LocalDateTime now = now();
        return NovaPagingUtils.from(noticeRepository.findAll(NoticeRepository.matches(query, now), PageRequest.of(page, size, NEWEST_FIRST)),
                notice -> NoticeDto.AdminNoticeResponse.of(notice, now));
    }

    @Transactional(readOnly = true)
    public NoticeDto.AdminNoticeResponse getForAdmin(Long noticeId) {
        return NoticeDto.AdminNoticeResponse.of(find(noticeId), now());
    }

    /** 숨긴 상태로 등록한다 */
    @Transactional
    public NoticeDto.AdminNoticeResponse create(UserInfo operator, NoticeDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        NoticeEntity notice = noticeRepository.save(NoticeEntity.create(request));
        AdminActivityContext.target(String.valueOf(notice.getId()));
        AdminActivityContext.change("제목", null, notice.getTitle());
        return NoticeDto.AdminNoticeResponse.of(notice, now());
    }

    @Transactional
    public NoticeDto.AdminNoticeResponse update(UserInfo operator, Long noticeId, NoticeDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        NoticeEntity notice = find(noticeId);
        AdminActivityContext.change("노출할 사이트", notice.getSite().getDesc(), request.site().getDesc());
        AdminActivityContext.change("제목", notice.getTitle(), request.title());
        AdminActivityContext.change("고정", notice.isPinned() ? "고정" : "고정 안 함", request.pinned() ? "고정" : "고정 안 함");
        AdminActivityContext.change("게시 일시", notice.getPublishAt().toString(), request.publishAt().toString());
        notice.update(request);
        return NoticeDto.AdminNoticeResponse.of(notice, now());
    }

    @Transactional
    public NoticeDto.AdminNoticeResponse changeVisibility(UserInfo operator, Long noticeId, boolean visible) {
        AdminPermissions.requireAdmin(operator);
        NoticeEntity notice = find(noticeId);
        AdminActivityContext.change("상태", notice.isVisible() ? "공개" : "숨김", visible ? "공개" : "숨김");
        notice.changeVisibility(visible);
        return NoticeDto.AdminNoticeResponse.of(notice, now());
    }

    /** 되돌릴 수 없다. 무엇을 지웠는지는 활동 기록에 제목으로 남는다 */
    @Transactional
    public void delete(UserInfo operator, Long noticeId) {
        AdminPermissions.requireAdmin(operator);
        NoticeEntity notice = find(noticeId);
        AdminActivityContext.change("제목", notice.getTitle(), null);
        noticeRepository.delete(notice);
    }

    private NoticeEntity find(Long noticeId) {
        return noticeRepository.findById(noticeId).orElseThrow(() -> notFound(noticeId));
    }

    private static RuntimeException notFound(Long noticeId) {
        return new NotFoundException(SystemErrorCode.NOTICE_NOT_FOUND).messageArgs(noticeId);
    }

    private LocalDateTime now() {
        return DisplayService.koreanNow(clock);
    }
}
