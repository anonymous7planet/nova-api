package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import com.nova.anonymousplanet.system.repository.FaqRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : FaqServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ) 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class FaqServiceTest {

    private static final UserInfo ADMIN = user(UserRoleCode.ADMIN);

    private final FaqRepository faqs = mock(FaqRepository.class);
    private final FaqService service = new FaqService(faqs);

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static FaqDto.SaveRequest request(String question, int sortOrder) {
        return new FaqDto.SaveRequest(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SERVICE, question, "Question", " ", null,
                "첫 줄\r\n둘째 줄", "Answer", null, "答案", sortOrder);
    }

    private FaqEntity saved(boolean visible) {
        FaqEntity faq = FaqEntity.create(request("질문", 1));
        faq.changeVisibility(visible);
        when(faqs.findById(1L)).thenReturn(Optional.of(faq));
        return faq;
    }

    @Test
    @DisplayName("등록하면 숨긴 상태이고, 공개와 숨김을 바꿀 수 있다")
    void createHiddenThenShow() {
        when(faqs.save(any())).thenAnswer(i -> i.getArgument(0));
        assertThat(service.create(ADMIN, request("질문", 1))).satisfies(faq -> {
            assertThat(faq.visible()).isFalse();
            assertThat(faq.siteName()).isEqualTo("Nova 광고 사이트");
        });

        saved(false);
        assertThat(service.changeVisibility(ADMIN, 1L, true).visible()).isTrue();
        assertThat(service.changeVisibility(ADMIN, 1L, false).visible()).isFalse();
    }

    private static Specification<FaqEntity> anySpec() {
        return any();
    }

    @Test
    @DisplayName("화면용 조회: 순서대로 읽고, 없는 언어는 한국어, 줄바꿈은 하나로 맞춘다")
    void screen() {
        FaqEntity faq = saved(true);
        when(faqs.findAll(anySpec(), eq(Sort.by("sortOrder", "id"))))
                .thenReturn(List.of(faq));

        assertThat(service.getFaqs(DisplaySiteCode.NOVA_WEB, null, "ja"))
                .containsExactly(new FaqDto.FaqItem(null, FaqCategoryCode.SERVICE, "질문", "첫 줄\n둘째 줄"));
        assertThat(service.getFaqs(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SERVICE, "zh").getFirst().answer()).isEqualTo("答案");
        assertThat(service.getFaqs(DisplaySiteCode.NOVA_WEB, null, "en").getFirst().question()).isEqualTo("Question");
    }

    @Test
    @DisplayName("수정은 통째로 바꾸고 공개 여부는 그대로 둔다")
    void update() {
        saved(true);
        assertThat(service.update(ADMIN, 1L, request("바꾼 질문", 5))).satisfies(faq -> {
            assertThat(faq.question()).isEqualTo("바꾼 질문");
            assertThat(faq.sortOrder()).isEqualTo(5);
            assertThat(faq.visible()).isTrue();
        });
    }

    @Test
    @DisplayName("삭제: 공개 중이어도 지우고, 없는 번호면 조회·수정·숨김·삭제 모두 404")
    void deleteAndNotFound() {
        FaqEntity faq = saved(true);
        service.delete(ADMIN, 1L);
        verify(faqs).delete(faq);

        assertThatThrownBy(() -> service.getForAdmin(9L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(ADMIN, 9L, request("질문", 1))).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.changeVisibility(ADMIN, 9L, true)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(ADMIN, 9L)).isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = {"MANAGER", "ANALYST", "USER"})
    @DisplayName("관리자보다 낮은 권한은 바꿀 수 없다")
    void forbidden(UserRoleCode role) {
        assertThatThrownBy(() -> service.create(user(role), request("질문", 1))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(user(role), 1L, request("질문", 1))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeVisibility(user(role), 1L, true)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(user(role), 1L)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(faqs);
    }
}
