package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.FaqRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : FaqService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ). 화면용 조회는 누구나, 관리자 조회는 매니저 이상(NovaAdminAccessInterceptor), 바꾸는 것은 관리자 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class FaqService {

    /** 화면에 보이는 순서. 순서가 같으면 먼저 등록한 것부터 */
    private static final Sort SCREEN_ORDER = Sort.by("sortOrder", "id");

    private final FaqRepository faqRepository;

    // ---------- 화면용 ----------

    @Transactional(readOnly = true)
    public List<FaqDto.FaqItem> getFaqs(DisplaySiteCode site, FaqCategoryCode category, String lang) {
        return faqRepository.findAll(FaqRepository.matches(new FaqDto.SearchQuery(site, category, true)), SCREEN_ORDER).stream()
                .map(faq -> FaqDto.FaqItem.of(faq, lang)).toList();
    }

    // ---------- 관리자용 ----------

    @Transactional(readOnly = true)
    public NovaPagingResponse<FaqDto.AdminFaqResponse> searchForAdmin(FaqDto.SearchQuery query, int page, int size) {
        return NovaPagingUtils.from(faqRepository.findAll(FaqRepository.matches(query), PageRequest.of(page, size, SCREEN_ORDER)), FaqDto.AdminFaqResponse::of);
    }

    @Transactional(readOnly = true)
    public FaqDto.AdminFaqResponse getForAdmin(Long faqId) {
        return FaqDto.AdminFaqResponse.of(find(faqId));
    }

    /** 숨긴 상태로 등록한다 */
    @Transactional
    public FaqDto.AdminFaqResponse create(UserInfo operator, FaqDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        FaqEntity faq = faqRepository.save(FaqEntity.create(request));
        AdminActivityContext.target(String.valueOf(faq.getId()));
        AdminActivityContext.change("질문", null, faq.getQuestion());
        return FaqDto.AdminFaqResponse.of(faq);
    }

    @Transactional
    public FaqDto.AdminFaqResponse update(UserInfo operator, Long faqId, FaqDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        FaqEntity faq = find(faqId);
        AdminActivityContext.change("노출할 사이트", faq.getSite().getDesc(), request.site().getDesc());
        AdminActivityContext.change("분류", faq.getCategory().getDesc(), request.category().getDesc());
        AdminActivityContext.change("질문", faq.getQuestion(), request.question());
        AdminActivityContext.change("순서", String.valueOf(faq.getSortOrder()), String.valueOf(request.sortOrder()));
        faq.update(request);
        return FaqDto.AdminFaqResponse.of(faq);
    }

    @Transactional
    public FaqDto.AdminFaqResponse changeVisibility(UserInfo operator, Long faqId, boolean visible) {
        AdminPermissions.requireAdmin(operator);
        FaqEntity faq = find(faqId);
        AdminActivityContext.change("상태", faq.isVisible() ? "공개" : "숨김", visible ? "공개" : "숨김");
        faq.changeVisibility(visible);
        return FaqDto.AdminFaqResponse.of(faq);
    }

    /** 되돌릴 수 없다. 무엇을 지웠는지는 활동 기록에 질문으로 남는다 */
    @Transactional
    public void delete(UserInfo operator, Long faqId) {
        AdminPermissions.requireAdmin(operator);
        FaqEntity faq = find(faqId);
        AdminActivityContext.change("질문", faq.getQuestion(), null);
        faqRepository.delete(faq);
    }

    private FaqEntity find(Long faqId) {
        return faqRepository.findById(faqId)
                .orElseThrow(() -> new NotFoundException(SystemErrorCode.FAQ_NOT_FOUND).messageArgs(faqId));
    }
}
