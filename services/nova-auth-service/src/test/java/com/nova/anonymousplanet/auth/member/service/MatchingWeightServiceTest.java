package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.auth.member.repository.MatchingWeightRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MatchingWeightServiceTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 변경: 권한, 합계 100, 같은 비율
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class MatchingWeightServiceTest {

    private final MatchingWeightRepository weights = mock(MatchingWeightRepository.class);
    private final MatchingWeightService service = new MatchingWeightService(weights);

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    private static MatchingWeightDto.UpdateRequest request(int hobby, int age, int region, int lifestyle) {
        return new MatchingWeightDto.UpdateRequest(hobby, age, region, lifestyle);
    }

    @BeforeEach
    void setUp() {
        MatchingWeightEntity current = MatchingWeightEntity.create(request(40, 25, 20, 15));
        ReflectionTestUtils.setField(current, "id", 1L);
        when(weights.getCurrent()).thenReturn(current);
        when(weights.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    @DisplayName("지난 비율은 고치지 않고 새로 추가한다")
    void update() {
        MatchingWeightDto.WeightResponse response = service.updateWeight(user(UserRoleCode.ADMIN), request(25, 25, 35, 15));
        assertThat(response.region()).isEqualTo(35);
        verify(weights).save(any());
        assertThat(service.getWeight().region()).as("지난 비율").isEqualTo(20);
    }

    @ParameterizedTest
    @CsvSource({"40, 25, 20, 14", "40, 25, 20, 16", "0, 0, 0, 0"})
    @DisplayName("더해서 100이 아니면 400")
    void invalidTotal(int hobby, int age, int region, int lifestyle) {
        assertThatThrownBy(() -> service.updateWeight(user(UserRoleCode.ADMIN), request(hobby, age, region, lifestyle)))
                .isInstanceOfSatisfying(NovaApplicationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.MATCHING_WEIGHT_TOTAL));
        verify(weights, never()).save(any());
    }

    @Test
    @DisplayName("지금과 같은 비율이면 새로 추가하지 않는다")
    void same() {
        assertThat(service.updateWeight(user(UserRoleCode.ADMIN), request(40, 25, 20, 15)).weightId()).isEqualTo(1L);
        verify(weights, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleCode.class, names = {"MANAGER", "ANALYST", "USER"})
    @DisplayName("관리자보다 낮은 권한은 바꿀 수 없다")
    void forbidden(UserRoleCode role) {
        assertThatThrownBy(() -> service.updateWeight(user(role), request(25, 25, 35, 15))).isInstanceOf(NovaApplicationException.class);
        verify(weights, never()).save(any());
    }
}
