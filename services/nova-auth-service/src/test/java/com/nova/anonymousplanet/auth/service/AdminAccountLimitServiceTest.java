package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.entity.AdminAccountLimitEntity;
import com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException;
import com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException;
import com.nova.anonymousplanet.auth.repository.AdminAccountLimitRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminAccountLimitServiceTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 권한별 인원 제한 단위 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminAccountLimitServiceTest {

    private final AdminAccountLimitRepository limitRepository = mock(AdminAccountLimitRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final AdminAccountLimitService service = new AdminAccountLimitService(limitRepository, userRepository);

    private void given(Integer maxSystem, Integer maxAdmin, Integer maxManager, Integer maxAnalyst, long... counts) {
        AdminAccountLimitEntity limit = AdminAccountLimitEntity.of(maxSystem, maxAdmin, maxManager, maxAnalyst);
        when(limitRepository.findForUpdate()).thenReturn(Optional.of(limit));
        when(limitRepository.findById(AdminAccountLimitEntity.ID)).thenReturn(Optional.of(limit));
        UserRoleCode[] roles = {UserRoleCode.SYSTEM, UserRoleCode.ADMIN, UserRoleCode.MANAGER, UserRoleCode.ANALYST};
        for (int i = 0; i < roles.length; i++) {
            when(userRepository.countByRoleAndStatusAndLoginIdIsNotNull(roles[i], UserStatusCode.NORMAL)).thenReturn(counts[i]);
        }
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("권한마다 따로 센다: 한 자리 남으면 통과, 딱 찼거나 넘었으면 409")
    void checkSeat() {
        given(10, 2, 3, 0, 9, 1, 3, 0);
        assertThatCode(() -> service.checkSeat(UserRoleCode.SYSTEM)).doesNotThrowAnyException();
        assertThatCode(() -> service.checkSeat(UserRoleCode.ADMIN)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.MANAGER)).isInstanceOf(AdminAccountLimitException.class);
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.ANALYST)).as("0은 받지 않음").isInstanceOf(AdminAccountLimitException.class);

        given(10, 2, null, null, 10, 5, 100, 100);
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.SYSTEM)).isInstanceOf(AdminAccountLimitException.class);
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.ADMIN)).isInstanceOf(AdminAccountLimitException.class);
        assertThatCode(() -> service.checkSeat(UserRoleCode.MANAGER)).as("null 은 제한 없음").doesNotThrowAnyException();
        assertThatCode(() -> service.checkSeat(UserRoleCode.ANALYST)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("사용 중인 최고관리자가 한 명이면 409(AUTH-409-04), 두 명이면 통과한다")
    void lastSuperAdmin() {
        given(10, null, null, null, 1, 5, 5, 5);
        assertThatThrownBy(service::checkNotLastSuperAdmin).isInstanceOf(LastAdminWithdrawException.class);
        given(10, null, null, null, 2, 0, 0, 0);
        assertThatCode(service::checkNotLastSuperAdmin).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("최고관리자는 제한과 지금 인원을 보고, 지금 인원보다 작게도 바꿀 수 있다")
    void getAndUpdate() {
        given(10, 20, 30, 10, 2, 1, 3, 4);
        UserInfo superAdmin = operator(UserRoleCode.SYSTEM);
        assertThat(service.getLimit(superAdmin)).isEqualTo(new AdminAccountDto.LimitResponse(10, 20, 30, 10, 2, 1, 3, 4));
        assertThat(service.updateLimit(superAdmin, new AdminAccountDto.LimitUpdateRequest(1, null, 1, 0)))
                .isEqualTo(new AdminAccountDto.LimitResponse(1, null, 1, 0, 2, 1, 3, 4));
    }

    @Test
    @DisplayName("최고관리자가 아니면 조회·변경 모두 403")
    void onlySuperAdmin() {
        for (UserRoleCode role : new UserRoleCode[]{UserRoleCode.ADMIN, UserRoleCode.MANAGER, UserRoleCode.ANALYST}) {
            assertThatThrownBy(() -> service.getLimit(operator(role))).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.updateLimit(operator(role), new AdminAccountDto.LimitUpdateRequest(1, 1, 1, 1))).isInstanceOf(ForbiddenException.class);
        }
        verifyNoInteractions(limitRepository);
    }
}
