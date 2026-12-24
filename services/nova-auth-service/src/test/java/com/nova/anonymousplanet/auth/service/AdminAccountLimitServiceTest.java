package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.entity.AdminAccountLimitEntity;
import com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException;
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

    private void given(Integer maxAdmin, Integer maxManager, long admins, long managers) {
        AdminAccountLimitEntity limit = AdminAccountLimitEntity.of(maxAdmin, maxManager);
        when(limitRepository.findForUpdate()).thenReturn(Optional.of(limit));
        when(limitRepository.findById(AdminAccountLimitEntity.ID)).thenReturn(Optional.of(limit));
        when(userRepository.countByRoleAndStatusAndLoginIdIsNotNull(UserRoleCode.ADMIN, UserStatusCode.NORMAL)).thenReturn(admins);
        when(userRepository.countByRoleAndStatusAndLoginIdIsNotNull(UserRoleCode.MANAGER, UserStatusCode.NORMAL)).thenReturn(managers);
    }

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    @Test
    @DisplayName("권한마다 따로 센다: 한 자리 남으면 통과, 딱 찼거나 넘었으면 409")
    void checkSeat() {
        given(2, 3, 1, 3);
        assertThatCode(() -> service.checkSeat(UserRoleCode.ADMIN)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.MANAGER)).isInstanceOf(AdminAccountLimitException.class);

        given(2, 0, 5, 0);
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.ADMIN)).isInstanceOf(AdminAccountLimitException.class);
        assertThatThrownBy(() -> service.checkSeat(UserRoleCode.MANAGER)).as("0은 받지 않음").isInstanceOf(AdminAccountLimitException.class);
    }

    @Test
    @DisplayName("null 이면 제한 없음")
    void unlimited() {
        given(null, null, 100, 100);
        assertThatCode(() -> service.checkSeat(UserRoleCode.ADMIN)).doesNotThrowAnyException();
        assertThatCode(() -> service.checkSeat(UserRoleCode.MANAGER)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("ADMIN 은 제한과 지금 인원을 보고, 지금 인원보다 작게도 바꿀 수 있다")
    void getAndUpdate() {
        given(null, null, 1, 3);
        UserInfo admin = operator(UserRoleCode.ADMIN);
        assertThat(service.getLimit(admin)).isEqualTo(new AdminAccountDto.LimitResponse(null, null, 1, 3));
        assertThat(service.updateLimit(admin, new AdminAccountDto.LimitUpdateRequest(2, 1)))
                .isEqualTo(new AdminAccountDto.LimitResponse(2, 1, 1, 3));
    }

    @Test
    @DisplayName("MANAGER 는 조회·변경 모두 403")
    void onlySuperAdmin() {
        UserInfo manager = operator(UserRoleCode.MANAGER);
        assertThatThrownBy(() -> service.getLimit(manager)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.updateLimit(manager, new AdminAccountDto.LimitUpdateRequest(1, 1))).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(limitRepository);
    }
}
