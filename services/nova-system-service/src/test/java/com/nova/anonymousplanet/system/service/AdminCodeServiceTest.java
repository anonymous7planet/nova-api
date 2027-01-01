package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.system.dto.v1.AdminCodeDto;
import com.nova.anonymousplanet.system.dto.v1.CommonCodeResponse;
import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : AdminCodeServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 공통 코드 관리 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminCodeServiceTest {

    private static final UserInfo ADMIN = user(UserRoleCode.SYSTEM);

    private final CommonCodeRepository codes = mock(CommonCodeRepository.class);
    private final AdminCodeService service = new AdminCodeService(codes);

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static CommonCodeEntity code(String id, String group, CommonCodeEntity parent, int order) {
        return CommonCodeEntity.create(id, group, id + " 이름", id + " name", null, null, parent, order);
    }

    private static AdminCodeDto.CreateRequest create(String id, String parent) {
        return new AdminCodeDto.CreateRequest(id, "REGION", parent, "서울", "Seoul", " ", null, 1);
    }

    @Test
    @DisplayName("조회: 숨긴 코드까지 트리로 묶고, 그룹을 비우면 모두 찾는다")
    void tree() {
        CommonCodeEntity korea = code("KOREA", "REGION", null, 1);
        CommonCodeEntity seoul = code("SEOUL", "REGION", korea, 1);
        CommonCodeEntity gangnam = code("GANGNAM", "REGION", seoul, 1);
        seoul.changeVisibility(false);
        when(codes.findAllByGroupCode(eq("REGION"), any(Sort.class))).thenReturn(List.of(gangnam, korea, seoul));
        when(codes.findAll(any(Sort.class))).thenReturn(List.of(korea));

        AdminCodeDto.CodeResponse root = service.getCodes("REGION").getFirst();
        assertThat(service.getCodes("REGION")).hasSize(1);
        assertThat(root.parentCodeId()).isNull();
        assertThat(root.children().getFirst().codeId()).isEqualTo("SEOUL");
        assertThat(root.children().getFirst().visible()).isFalse();
        assertThat(root.children().getFirst().children().getFirst().parentCodeId()).isEqualTo("SEOUL");
        assertThat(service.getCodes(" ")).hasSize(1);
    }

    @Test
    @DisplayName("추가: 빈 일본어·중국어 이름은 비워 두어 한국어로 보인다")
    void createsCode() {
        when(codes.findByCodeId("KOREA")).thenReturn(Optional.of(code("KOREA", "REGION", null, 1)));
        when(codes.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        AdminCodeDto.CodeResponse created = service.create(ADMIN, create("SEOUL", "KOREA"));
        assertThat(created.parentCodeId()).isEqualTo("KOREA");
        assertThat(created.nameJa()).isNull();
        assertThat(created.visible()).isTrue();
    }

    @Test
    @DisplayName("추가: 이미 있거나 동시에 추가하면 409, 상위 코드가 없거나 다른 그룹이면 400")
    void createFailures() {
        when(codes.existsById("OLD")).thenReturn(true);
        assertError(() -> service.create(ADMIN, create("OLD", null)), SystemErrorCode.CODE_ALREADY_EXISTS);
        when(codes.findByCodeId("SOCCER")).thenReturn(Optional.of(code("SOCCER", "HOBBY", null, 1)));
        assertError(() -> service.create(ADMIN, create("SEOUL", "SOCCER")), SystemErrorCode.INVALID_PARENT_CODE);
        assertError(() -> service.create(ADMIN, create("SEOUL", "NONE")), SystemErrorCode.INVALID_PARENT_CODE);
        verify(codes, never()).saveAndFlush(any());
        when(codes.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("중복"));
        assertError(() -> service.create(ADMIN, create("SEOUL", null)), SystemErrorCode.CODE_ALREADY_EXISTS);
    }

    private static void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, SystemErrorCode expected) {
        assertThatThrownBy(call).isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    @Test
    @DisplayName("수정은 표시 여부를 건드리지 않고, 숨긴 코드는 다시 표시할 수 있다")
    void updateAndVisibility() {
        CommonCodeEntity seoul = code("SEOUL", "REGION", null, 1);
        when(codes.findByCodeId("SEOUL")).thenReturn(Optional.of(seoul));
        assertThat(service.changeVisibility(ADMIN, "SEOUL", false).visible()).isFalse();
        AdminCodeDto.CodeResponse updated = service.update(ADMIN, "SEOUL", new AdminCodeDto.UpdateRequest("서울시", "Seoul City", "ソウル", "", 5));
        assertThat(updated.name()).isEqualTo("서울시");
        assertThat(updated.nameZh()).isNull();
        assertThat(updated.sortOrder()).isEqualTo(5);
        assertThat(updated.visible()).isFalse();
        seoul.changeUseStatus(false);
        assertThat(service.changeVisibility(ADMIN, "SEOUL", true).visible()).isTrue();
        assertThatThrownBy(() -> service.changeVisibility(ADMIN, "NONE", true)).isInstanceOf(NotFoundException.class);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = {"ADMIN", "MANAGER", "ANALYST", "USER"})
    @DisplayName("추가·수정·숨김은 관리자 이상만 할 수 있다")
    void onlyAdmin(UserRoleCode role) {
        assertThatThrownBy(() -> service.create(user(role), create("SEOUL", null))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.update(user(role), "SEOUL", null)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.changeVisibility(user(role), "SEOUL", false)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(codes);
    }

    @Test
    @DisplayName("공개 조회에서는 숨긴 최상위·하위 코드가 모두 빠지고, 캐시를 켜도 바꾸면 바로 반영된다")
    void hiddenFromPublic() {
        try (var context = new AnnotationConfigApplicationContext(CacheConfiguration.class)) {
            CommonCodeRepository repository = context.getBean(CommonCodeRepository.class);
            CommonCodeEntity korea = code("KOREA", "REGION", null, 1);
            korea.addChild(code("SEOUL", "REGION", korea, 1));
            CommonCodeEntity busan = code("BUSAN", "REGION", korea, 2);
            busan.changeVisibility(false);
            korea.addChild(busan);
            when(repository.findRootCodesByGroupCode("REGION")).thenReturn(List.of(korea));
            when(repository.findByCodeId("KOREA")).thenReturn(Optional.of(korea));
            CodeService publicService = context.getBean(CodeService.class);

            assertThat(publicService.getCodeTree("REGION", "ko").getFirst().children()).extracting(CommonCodeResponse::codeId).containsExactly("SEOUL");
            context.getBean(AdminCodeService.class).changeVisibility(ADMIN, "KOREA", false);
            assertThat(publicService.getCodeTree("REGION", "ko")).isEmpty();
        }
    }

    @Configuration
    @EnableCaching
    @Import({CodeService.class, AdminCodeService.class})
    static class CacheConfiguration {

        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager();
        }

        @Bean
        CommonCodeRepository commonCodeRepository() {
            return mock(CommonCodeRepository.class);
        }
    }
}
